# 奖品员工关联（票号分配）REST API 文档

> 模块：抽奖系统 - 奖品员工关联（un_prize_people 表）
> 基础路径：`/api/admin/unPrizePeople`
> 请求方式：**全部为 POST**（PUT/DELETE 不经过网关拦截；参数一般在 body，接口 3 的活动编码走路径变量，同构 UnActivityPeopleApi.md 的 `/activity/{code}`）
> 鉴权：管理端暂不校验（内网/开发期假定可信）；接口 1/2 为**小程序端**接口凭登录态 `openid` 自证身份，接口 3 为**管理端**接口

---

## 统一响应结构

所有接口返回统一 JSON 结构 `ApiResult<T>`：

```json
{
  "code": 0,      // 0 = 成功，1 = 失败（业务校验不通过）
  "msg": "ok",    // 失败时为具体错误信息（中文）
  "data": ...     // 成功时的数据；失败时为 null；无数据接口为 null
}
```

前端判断约定：**`code === 0` 视为成功**，其余情况直接展示 `msg`。

---

## 写入时机（重要，本模块无新增/删除接口）

本表数据由管理端调用 PrizeController 的「**构建抽奖人数**」接口触发写入（见 PrizeApi.md 第 8 节）：

1. 服务端按奖项因子算完每人票数后，自动给每人**随机分配**票号（总票数 N 作为号码池 1~N，洗牌后按每人票数切牌，号码全局不重复、恰好分完）并落库本表；
2. 同时通过 WebSocket 向**在线用户**逐人定向推送 `PRIZE_ASSIGN`（消息协议见 WebSocketPrompt.md），实时展示自己的票号。

本模块当前只提供**查询接口**，供错过 WS 推送（不在线/断线/晚进小程序）的用户主动兜底查询。

---

## 数据模型：UnPrizePeople

> 「查自己的参与票号」（`/my`，进行中）与「查自己的参与记录」（`/my/history`，已定局）返回的都是联表扩展结构
> `UnPrizePeopleDetail`：下表全部字段 + 3 个奖品联表字段——`prizeName`（奖品名称）/
> `prizeNum`（**剩余份数**，多轮开奖每开一轮减 1）/ `prizeEnable`（奖品启用状态，`false` 即份数已抽完/奖项已结束）。

| 字段 | 类型 | 说明 |
|---|---|---|
| `id` | number | 主键 |
| `prizeCode` | string | 奖品编码（关联 prize.PrizeCode），按此字段区分奖项 |
| `peopleCode` | string | 员工编码（关联 people.PeopleCode） |
| `activityCode` | string | 活动编码（关联 activity.ActivityCode） |
| `prizeNumber` | string | **该员工分到的全部票号，用 `\|\|` 分隔的拼接串**（如 `"12\|\|5\|\|33"`），不是数组 |
| `winPrize` | boolean / null | 是否中奖：`true` 中奖 / `false` 未中奖；**开奖前（未参与开奖）为 `null`** |
| `winNumber` | string / null | 中奖号码（仅中奖时有值）；**开奖前为 `null`** |
| `winRound` | number / null | 中奖轮次：该奖品第几次开奖（1 起）；仅中奖行有值，未中奖/未开奖为 `null` |
| `enable` | boolean | 是否启用：`true` 启用 / `false` 禁用 |
| `addTime` | string | 分配时间，**后端维护，前端只读** |
| `updateTime` | string / null | 最近修改时间，开奖回填中奖结果时才有值 |

### 字段格式约定

- `prizeNumber` 前端需 `split("||")` 得到票号数组，**分隔符是两个竖线**，不是单个 `|`
- 票号为数字字符串（`"1"` ~ 总票数），如需展示三位数效果（007）前端自行补零
- 开奖前 `winPrize`/`winNumber`/`winRound` 为 `null`，前端**判 null** 处理，不要当 `false`/`""` 消费
- 多轮开奖：中奖行回填后 `enable` 置为 `false`（票号退出后续轮次号码池，同一员工不会被重复抽中同一奖项）
- 同一人可能返回**多行**：每个奖项各一行（一个员工在一个奖项下只有一行），按 `prizeCode` 区分
- 时间字段格式为 ISO：`"2026-12-21T15:30:25"`（注意中间有 `T`）

---

## 接口列表

### 1. 查自己的参与票号

- **POST** `/api/admin/unPrizePeople/my`
- **Body**：`application/json`

```json
{ "openid": "oXyz1234567890" }
```

> 注意：字段名是**小写 `openid`**（与微信侧命名一致，同 checkSign/signByToken 约定），传 `openId` 会报 `openId 不能为空`。

- **说明**：凭小程序登录态 `openid` 反查绑定的人员，联表查 `un_prize_people` + `prize`，返回分配行 + 奖品信息（`UnPrizePeopleDetail`，每个奖项一行）
  - **过滤规则**：只返回**进行中**的行——启用的分配行（`enable=true`）、自己未中奖（`winNumber` 为空）且所属奖品未抽完（`prizeEnable` 不为 `false`）
  - 已中奖的行、已结束奖项（含"已开奖未中奖"）的行都**不在本接口返回**，走 `/my/history`（中奖信息同时有 `PRIZE_WIN` WebSocket 推送）
- **校验规则**（不通过返回 `code: 1`）：
  - `openid` 必填
  - openid 未绑定任何人员：msg 为 `人员不存在，openId: {openid}`（提示用户先扫码签到完成绑定）
- **返回**：`data` 为 UnPrizePeopleDetail **数组**（按 id 倒序），行字段 = UnPrizePeople 全部字段 + 三个奖品联表字段（`prizeName`/`prizeNum`/`prizeEnable`）
  - 该人还没被分配过票号（管理端未构建 / 不在该活动 / 全部已中奖）：返回**空数组 `[]`** 且 `code: 0`，不算错误

```json
{
  "code": 0,
  "msg": "ok",
  "data": [
    {
      "id": 12,
      "prizeCode": "PZ20261211143025K7M3",
      "peopleCode": "EMP001",
      "activityCode": "ACT20261211143025K7M3",
      "prizeNumber": "12||5||33",
      "winPrize": false,
      "winNumber": null,
      "winRound": null,
      "enable": true,
      "addTime": "2026-12-21T15:30:25",
      "updateTime": "2026-12-21T16:00:00",
      "prizeName": "蓝牙耳机",
      "prizeNum": 5,
      "prizeEnable": false
    }
  ]
}
```

---

### 2. 查自己的参与记录（历史侧，含中奖与已开奖未中奖）

- **POST** `/api/admin/unPrizePeople/my/history`
- **Body**：`application/json`

```json
{ "openid": "oXyz1234567890" }
```

> 字段名同样是**小写 `openid`**，约定与 `/my` 一致。

- **说明**：与 `/my` 互补——`/my` 只返回进行中的票号，本接口返回**已定局**的参与记录，两类行混在一个数组里，前端按字段自辨：
  - **中奖行**：`winNumber` 非 `null`（`winRound`=第几轮中的，1 起）；`prizeEnable=true` 表示该奖项还有后续轮次（多轮中途的中奖）
  - **已开奖未中奖行**：`winNumber` 为 `null` 且 `prizeEnable=false`（奖项已抽完/停用，自己没中）
  - 掉线错过 `PRIZE_WIN` 推送的用户在此兜底查询开奖结果
- **校验规则**（不通过返回 `code: 1`）：
  - `openid` 必填
  - openid 未绑定任何人员：msg 为 `人员不存在，openId: {openid}`（提示用户先扫码签到完成绑定）
- **返回**：`data` 为 UnPrizePeopleDetail **数组**（按最近动态倒序：中奖时间/标记未中奖时间）
  - **同一奖项多轮中奖是多行**（`winRound` 区分第几轮中的）；每个"已开奖未中奖"的奖项一行
  - 与 `/my` **互斥不重叠**：一行数据只会出现在其中一个接口里
  - 还没有任何已定局的参与：返回**空数组 `[]`** 且 `code: 0`，不算错误

```json
{
  "code": 0,
  "msg": "ok",
  "data": [
    {
      "id": 15,
      "prizeCode": "PZ20261211143025K7M3",
      "peopleCode": "EMP001",
      "activityCode": "ACT20261211143025K7M3",
      "prizeNumber": "12||5||33",
      "winPrize": true,
      "winNumber": "33",
      "winRound": 2,
      "enable": false,
      "addTime": "2026-12-21T15:30:25",
      "updateTime": "2026-12-21T18:00:00",
      "prizeName": "蓝牙耳机",
      "prizeNum": 3,
      "prizeEnable": true
    },
    {
      "id": 18,
      "prizeCode": "PZ20261222090000K7M3",
      "peopleCode": "EMP001",
      "activityCode": "ACT20261211143025K7M3",
      "prizeNumber": "7||21",
      "winPrize": false,
      "winNumber": null,
      "winRound": null,
      "enable": true,
      "addTime": "2026-12-22T10:00:00",
      "updateTime": "2026-12-22T11:00:00",
      "prizeName": "保温杯",
      "prizeNum": 0,
      "prizeEnable": false
    }
  ]
}
```

> 示例两行即两种状态：第 1 行第 2 轮中奖（`winRound=2`，行 `enable=false` 属正常——票号已退出后续轮次，该奖项还剩 3 份未开）；
> 第 2 行"保温杯"已全部抽完（`prizeNum=0`、`prizeEnable=false`）但自己未中奖（`winNumber=null`），即"已开奖未中奖"。

---

### 3. 按活动查票号分配/中奖记录（管理端）

- **POST** `/api/admin/unPrizePeople/activity/{code}`（`code` = 活动编码，路径变量）
- 示例：`POST /api/admin/unPrizePeople/activity/ACT20261211143025K7M3`
- **说明**：管理端按活动联表查 `un_prize_people` + `prize`，返回该活动**全部分配行** + 奖品信息（`UnPrizePeopleDetail`）。
  与接口 1/2 不同：**不过滤行状态**——分配行（未开奖）与中奖行（已回填）都返回，消费方按字段自辨：
  - **中奖行**：`winNumber` 非 `null`——管理端「人员配置」抽屉只取这类行，按 `peopleCode` 把中奖奖项（`prizeName`）标记到成员列表
    （中奖后人员跨活动禁用不再参与后续抽奖，见 PrizeApi.md 接口 9 的「中奖者跨活动禁用」）
  - **分配行**：`winNumber` 为 `null`（未开奖或已标未中奖），一般不消费
  - 中奖行的行级 `enable=false` 属正常（中奖行退出后续轮次号码池），**不要据此过滤**
- **返回**：`data` 为 UnPrizePeopleDetail **数组**（按 id 倒序）
  - **同一人可能多行**（每个奖项各一行），按 `peopleCode` 分组消费
  - 该活动还没有任何票号分配：返回**空数组 `[]`** 且 `code: 0`，不算错误

```json
{
  "code": 0,
  "msg": "ok",
  "data": [
    {
      "id": 15,
      "prizeCode": "PZ20261211143025K7M3",
      "peopleCode": "EMP001",
      "activityCode": "ACT20261211143025K7M3",
      "prizeNumber": "12||5||33",
      "winPrize": true,
      "winNumber": "33",
      "winRound": 2,
      "enable": false,
      "addTime": "2026-12-21T15:30:25",
      "updateTime": "2026-12-21T18:00:00",
      "prizeName": "蓝牙耳机",
      "prizeNum": 3,
      "prizeEnable": true
    }
  ]
}
```

---

## 接入注意事项

1. **所有请求都是 POST**，不要用 PUT/DELETE。
2. `openid` 是**小写**字段名，在 JSON body 里，不在 URL 上。
3. 查不到分配记录返回**空数组 `[]`** 且 `code: 0`，不算错误，前端注意区分"还没有票号"与"请求失败"。
4. **推送为主、查询兜底**：在线用户优先消费 WS `PRIZE_ASSIGN` 实时推送（data 里带 `prizeName`，展示更友好）；本接口用于掉线/晚进小程序时的兜底与刷新，两者数据一致。开奖结果同理：WS `PRIZE_WIN` 为主，「查自己的参与记录」（`/my/history`）兜底。
5. 错误处理统一按 `code !== 0` 处理，`msg` 可直接 toast 给用户；openid 未绑定时引导用户先签到。
6. 管理端**重复构建**会重置未中奖者的票号（旧号码作废重新分配；已中奖者的中奖记录保留、不参与重新发号），前端如已缓存旧票号，建议每次进入票号页以本接口/最新推送为准，不要只信缓存。
