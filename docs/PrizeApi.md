# 奖品管理 REST API 文档

> 模块：抽奖系统 - 奖品管理（prize 表）
> 基础路径：`/api/admin/prize`
> 请求方式：**全部为 POST**（安全约定：参数不进 URL、PUT/DELETE 不经过网关拦截；动作靠路径后缀区分）
> 鉴权：管理端暂不校验（内网/开发期假定可信）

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

## 数据模型：Prize

| 字段 | 类型 | 说明 |
|---|---|---|
| `id` | number | 主键 |
| `prizeCode` | string | 奖品编码（唯一，有索引；**新增不传时后端自动生成**，前缀 `PZ`，如 `PZ20261211143025K7M3`） |
| `prizeName` | string | 奖品名称（新增必填） |
| `prizeNum` | number | 奖品数量（不可为负数） |
| `activityCode` | string | 绑定的活动编码（**可空** = 未绑定任何活动；同一奖品同一时间只挂在一个活动下，通过「绑定活动」接口写入，普通更新接口不暴露该字段修改） |
| `enable` | boolean | 是否启用：`true` 启用 / `false` 禁用（**新增不传默认 `true`**） |
| `factor` | boolean | 是否启用抽奖因子：`true` 走 `prize_factor` 因子配置抽奖 / `false` 普通抽奖（**新增不传默认 `false`**；因子明细配置见 PrizeFactorApi.md） |
| `addTime` | string | 创建时间，**后端维护，前端只读** |
| `updateTime` | string | 最近修改时间，**后端维护，前端只读** |

### 字段格式约定

- 时间字段格式为 ISO：`"2026-12-11T15:30:25"`（注意中间有 `T`），前端格式化展示时自行处理
- `enable` 是 **JSON 布尔值**（`true`/`false`），不是 0/1，不要传数字

---

## 接口列表

### 1. 新增奖品

- **POST** `/api/admin/prize`
- **Body**：`application/json`

```json
{
  "prizeName": "蓝牙耳机",
  "prizeNum": 5,
  "enable": true
}
```

> `prizeCode` 不传由后端生成；要指定也可以传（如 `"PZ001"`），重复会失败。

- **校验规则**（不通过返回 `code: 1`）：
  - `prizeName` 必填
  - `prizeNum` 可传，传了不能是负数
  - `enable` 可传，不传默认 `true`
  - 奖品编码重复会失败（后端校验）
- **返回**：`data` 为新增成功后的完整 Prize 对象（含 id、生成的编码、时间戳）

```json
{
  "code": 0,
  "msg": "ok",
  "data": {
    "id": 1,
    "prizeCode": "PZ20261211143025K7M3",
    "prizeName": "蓝牙耳机",
    "prizeNum": 5,
    "enable": true,
    "addTime": "2026-12-11T14:30:25",
    "updateTime": "2026-12-11T14:30:25"
  }
}
```

---

### 2. 奖品列表

- **POST** `/api/admin/prize/list`
- **Query 参数**（注意：enable 在 URL 上，不在 body 里）：

| 参数 | 必填 | 说明 |
|---|---|---|
| `enable` | 否 | `true`=只查启用的，`false`=只查禁用的；不传查全部 |

- 示例：`POST /api/admin/prize/list?enable=true` 或 `POST /api/admin/prize/list`
- 传了 `true`/`false` 以外的值会返回 `code: 1`，msg 为 `enable 参数需为 true/false`
- **返回**：`data` 为 Prize 数组（按 id 倒序，新奖品在前）

```json
{
  "code": 0,
  "msg": "ok",
  "data": [
    {
      "id": 1,
      "prizeCode": "PZ20261211143025K7M3",
      "prizeName": "蓝牙耳机",
      "prizeNum": 5,
      "enable": true,
      "addTime": "2026-12-11T14:30:25",
      "updateTime": "2026-12-11T14:30:25"
    }
  ]
}
```

---

### 3. 奖品详情

- **POST** `/api/admin/prize/{id}`
- **路径参数**：`id` - 奖品主键
- **返回**：`data` 为单个 Prize 对象；id 不存在返回 `code: 1`

---

### 4. 按奖品编码查询

- **POST** `/api/admin/prize/code/{code}`
- **路径参数**：`code` - 奖品编码（如 `PZ20261211143025K7M3`）
- **返回**：`data` 为单个 Prize 对象；不存在返回 `code: 1`

---

### 5. 更新奖品

- **POST** `/api/admin/prize/{id}/update`
- **Body**：`application/json`（**部分更新**：只传需要改的字段，未传的字段不会被覆盖）

```json
{
  "prizeName": "无线蓝牙耳机",
  "prizeNum": 3,
  "enable": false
}
```

- **校验规则**：`prizeNum` 传了不能是负数；`prizeCode` 传了会和别的奖品查重
- **注意**：`addTime` 不允许修改（传了也会被忽略）；`updateTime` 由后端自动刷新
- **返回**：`data` 为更新后的完整 Prize 对象；id 不存在返回 `code: 1`

---

### 6. 删除奖品

- **POST** `/api/admin/prize/{id}/delete`
- **路径参数**：`id` - 奖品主键
- **返回**：`data` 为 `null`，`code: 0` 即删除成功；id 不存在返回 `code: 1`

```json
{ "code": 0, "msg": "ok", "data": null }
```

---

### 7. 绑定活动

- **POST** `/api/admin/prize/bind`
- **Query 参数**（注意：两个参数都在 URL 上，不在 body 里）：

| 参数 | 必填 | 说明 |
|---|---|---|
| `prizeCode` | 是 | 奖品编码（如 `PZ20261211143025K7M3`） |
| `activityCode` | 是 | 要绑定的活动编码（如 `ACT20261211143025K7M3`） |

- 示例：`POST /api/admin/prize/bind?prizeCode=PZ20261211143025K7M3&activityCode=ACT20261211143025K7M3`
- **业务规则**：
  - 同一奖品同一时间只能挂在一个活动下
  - 奖品已绑定**同一**活动时重复提交 → 幂等成功（`code: 0`），不会重复写库，前端重试安全
  - 奖品已绑定**其他**活动 → 冲突，返回 `code: 1`，**`data` 不为 null**，`data.activity` 为当前占用活动的完整信息（前端可直接展示占用方，见下方冲突示例）
- **返回**：`data` 为 `{ prize, activity }` 复合对象，绑定成功后前端可直接展示活动名，无需二次查询

成功示例：

```json
{
  "code": 0,
  "msg": "ok",
  "data": {
    "prize": {
      "id": 1,
      "prizeCode": "PZ20261211143025K7M3",
      "prizeName": "蓝牙耳机",
      "prizeNum": 5,
      "activityCode": "ACT20261211143025K7M3",
      "enable": true,
      "addTime": "2026-12-11T14:30:25",
      "updateTime": "2026-12-21T10:05:00"
    },
    "activity": {
      "id": 3,
      "activityCode": "ACT20261211143025K7M3",
      "activityName": "年会抽奖",
      "beginTime": "2026-12-30T18:00:00",
      "endTime": "2026-12-30T21:00:00",
      "enable": true,
      "activityType": 2,
      "auto": false
    }
  }
}
```

冲突示例（奖品已被其他活动占用）：

```json
{
  "code": 1,
  "msg": "该奖品已绑定活动[年会抽奖]，编码: ACT20261211143025K7M3",
  "data": {
    "activity": {
      "id": 3,
      "activityCode": "ACT20261211143025K7M3",
      "activityName": "年会抽奖",
      "beginTime": "2026-12-30T18:00:00",
      "endTime": "2026-12-30T21:00:00",
      "enable": true,
      "activityType": 2,
      "auto": false
    }
  }
}
```

失败示例（`data` 为 `null` 的普通失败）：

| 场景 | msg |
|---|---|
| 奖品编码不存在 | `奖品不存在，编码: PZxxx` |
| 活动编码不存在 | `活动不存在，编码: ACTxxx` |
| 参数为空 | `活动编码不能为空` / `奖品编码不能为空` |

---

### 8. 构建抽奖人数（触发票号分配）

- **POST** `/api/admin/prize/build/prizeNumber`
- **Query 参数**（注意：两个参数都在 URL 上，不在 body 里，同「绑定活动」）：

| 参数 | 必填 | 说明 |
|---|---|---|
| `activityCode` | 是 | 活动编码 |
| `prizeCode` | 是 | 奖品编码（奖品必须已绑定该活动） |

- 示例：`POST /api/admin/prize/build/prizeNumber?activityCode=ACT20261211143025K7M3&prizeCode=PZ20261211143025K7M3`
- **计票规则**：活动每个关联人员初始 20 票，按奖项因子（`prize_factor`，明细见 PrizeFactorApi.md）逐项累加，单人上限 40 票
  - `START` 按入职时间分档加票 / `All` 按来源活动得票总榜名次加票 / `PEOPLE` 个人得票×系数
  - `All`/`PEOPLE` 的数据来自来源问卷的落库结果，**来源问卷需先关闭统计**（投票进行中不落库，相关因子按 0 票容错不报错）
- **副作用（重要，前端联调必读）**：
  - 算完票数即触发**随机票号分配**：总票数 N（所有人票数之和）作为号码池 1~N，随机洗牌后按每人票数切牌——每人拿到"自己票数个"互不重复的号码，1~N 恰好全部分完，无剩无缺；分配结果落库 `un_prize_people`
  - 分配完成后服务端通过 **WebSocket 向每个在线用户定向推送 `PRIZE_ASSIGN`**（消息协议见 WebSocketPrompt.md，data 含各自票号数组）；不在线/未绑定 openId 的用户不推，不影响接口返回
  - **重复调用会重新分配**：先删该奖品**未中奖**旧分配再重新分配（以最后一次调用为准），前端重复点击不会产生脏数据；**已中奖的行保留**（多轮开奖下历史中奖记录不会被重建清掉），且已中奖者不参与重新发号、号码池按未中奖人员票数总和构建
  - **与开奖互斥**：同一奖品"构建"与"开奖"不能同时进行，开奖滚动期（约 3 秒×份数）内的构建调用返回 `code: 1`，msg 为 `该奖品正在分配或开奖中，请稍候`
  - 错过 WS 推送的用户，小程序可调「查自己的参与票号」接口兜底（见 UnPrizePeopleApi.md）
- **校验规则**（不通过返回 `code: 1`）：

| 场景 | msg |
|---|---|
| 参数为空 | `活动编码不能为空` / `奖品编码不能为空` |
| 奖品未绑定任何活动 | `奖品未绑定活动，请先绑定活动` |
| 奖品绑定的是其他活动 | `奖品未绑定该活动: {活动编码}` |

- **返回**：`data` 为复合对象 `{ prize, factors, people, peopleVotes }`
  - `prize`：完整 Prize 对象（见本文件数据模型）
  - `factors`：该奖品因子数组（结构见 PrizeFactorApi.md）
  - `people`：活动关联人员数组（含未签到，结构见 UnActivityPeopleApi.md）
  - `peopleVotes`：`{ 员工编码: 票数 }` 映射

```json
{
  "code": 0,
  "msg": "ok",
  "data": {
    "prize": { "id": 1, "prizeCode": "PZ20261211143025K7M3", "prizeName": "蓝牙耳机", "prizeNum": 5, "activityCode": "ACT20261211143025K7M3", "enable": true, "factor": true },
    "factors": [
      { "id": 1, "factorCode": "PZF20261220...", "prizeCode": "PZ20261211143025K7M3", "factorName": "入职时间", "factorType": 0, "enable": true, "factorBusiness": "START", "formActivityCode": null, "factorContent": "10||8||5||3||1" }
    ],
    "people": [
      { "id": 1, "unCode": "UN20261213001", "activityCode": "ACT20261211143025K7M3", "peopleCode": "EMP001", "enable": true, "sign": true, "createTime": "2026-12-13T15:30:25" }
    ],
    "peopleVotes": { "EMP001": 32, "EMP002": 25 }
  }
}
```

---

### 9. 开奖（一次调用抽完整个奖项，每轮随机滚动 3 秒定中奖票号）

- **POST** `/api/admin/prize/begin/prize`
- **Query 参数**（在 URL 上，不在 body 里）：

| 参数 | 必填 | 说明 |
|---|---|---|
| `prizeCode` | 是 | 奖品编码（必须已通过第 8 节构建过票号分配） |

- 示例：`POST /api/admin/prize/begin/prize?prizeCode=PZ20261211143025K7M3`
- **开奖规则（一次抽完）**：
  - 号码池 = 该奖品 `un_prize_people` 中 `Enable=true` 的全部分配行，各行 `prizeNumber` 按 `||` 拆开合并（票号全局不重复）
  - 奖品份数（`prize.prizeNum`，NULL 按 1 份）有多少就**逐轮抽多少**：每轮服务端用随机数滚动 **3 秒**（号码每 50ms 跳变一次），**停下的号码即本轮中奖票号**
  - **中奖者即轮出局（整行退出）**：中奖员工所在分配行回填 `winPrize=true`、`winNumber=中奖票号`、`winRound=第几轮`、`enable=false`、`updateTime` 刷新——该员工名下**全部票号**下一轮起退出号码池，同一员工不会被重复抽中同一奖项
  - **每轮占用一份份数**：`prize.prizeNum` 减 1；**减到 0 时自动禁用奖品**（`prize.enable` 置为 `false`），标识该奖项已抽完，默认奖品列表不再出现
  - **每轮中奖即禁、推送延后**：每轮开出中奖号后**只收集 `PRIZE_WIN` 待推报文，暂不发送**（**一条报文一个中奖者、字段与旧版一致**）；随后执行**中奖者跨活动禁用**：中奖过的人员不能再参与别的抽奖——查扣减后仍有剩余份数（`prizeNum` 不为 0）的奖品，取其活动编码，禁两处：① 中奖者在这些活动 `un_activity_people` 表里的关联记录批量置 `enable=false`，后续「构建抽奖人数」按 `enable=true` 过滤号码池即被排除；② 中奖者在这些活动 `un_prize_people` 表里未中奖的启用分配行批量置 `enable=false`——**先建号后开奖**的时序下票号立即退出已构建的号码池，不等重建。中奖者在本奖品的中奖行上面已置 `enable=false`，不会被本步误伤
  - 全部轮次结束后：**先统一 WebSocket 推送**收集好的 `PRIZE_WIN` 给各中奖员工本人（消息协议见 WebSocketPrompt.md；openId 未绑定 / 不在线只跳过，不影响开奖结果——滚动期间不剧透，结果定格后各中奖者同时收到）；**推送完中奖者后，本轮未中奖参与者逐人定向推送 `PRIZE_NOT_WIN` 未中奖提示**（报文只带 `activityCode`/`prizeCode`/`prizeName`，无 number；历史轮已中奖者不在本轮参与列表、不会被误推），再将该奖品下**其余参与人**的分配行批量标记 `winPrize=false`（只标仍为 `null` 的启用行，收尾做一次）
  - **参与票号提前抽干**（参与人数少于份数）：抽到没人可抽即**提前收场，不再报错**——已开出的中奖正常返回，返回值 `prizeNum` > 0 即此情形
- **联调注意（重要）**：
  - 接口**同步阻塞约 3 秒 × 份数**（每轮滚动 3 秒，总耗时随份数线性增长），前端请求 `timeout` 建议设 **3 秒×份数 + 5 秒以上**（部署链路若有 nginx 等网关，注意默认 `proxy_read_timeout 60s`）；滚动动画可前端本地配合做，接口返回后按 `winners` 顺序逐条出结果
  - 开奖全程（约 3 秒×份数）同一奖品重复调用 → `code: 1`，msg 为 `该奖品正在分配或开奖中，请稍候`（防手抖双击开出两个号；开奖期调「构建抽奖人数」同样会被拒绝）
  - 全部抽完后（`prizeNum=0` 自动禁用）再调返回 `code: 1`（msg `该奖项已抽完`）
  - 大屏展示用接口返回值（含姓名）；员工小程序端收 WS 推送：中奖员工收 `PRIZE_WIN`（报文结构未变），未中奖员工收 `PRIZE_NOT_WIN` 提示——**新增消息类型**，旧版小程序收到未知类型自动忽略、不影响运行，需小程序发版增加"未中奖"提示处理后用户才有感知；掉线/晚进用户 REST 兜底走 `/my` 与 `/my/history`（见 UnPrizePeopleApi.md）
- **校验规则**（不通过返回 `code: 1`）：

| 场景 | msg |
|---|---|
| 参数为空 | `奖品编码不能为空` |
| 奖品编码不存在 | `奖品不存在，编码: PZxxx` |
| 未构建票号分配 | `该奖品还没有票号分配记录，请先构建抽奖人数` |
| 份数已开完（prizeNum<=0） | `该奖项已抽完` |
| 参与票号已抽干（上次开奖已把参与人抽干） | `该奖项参与票号已抽完` |
| 分配数据异常（首轮票号池为空） | `票号池为空，分配数据异常: PZxxx` |
| 同奖品分配/开奖进行中（互斥） | `该奖品正在分配或开奖中，请稍候` |

- **返回**：`data` 为 `{ prizeCode, prizeName, winners, prizeNum }`；`winners` 为**本次开出的全部中奖信息列表**，每项 `{ number, peopleCode, peopleName, round }`（`round`=第几轮开出、1 起）；`prizeNum`=占用后剩余份数，`0` 即已抽完，`>0` 即参与人数少于份数提前收场

```json
{
  "code": 0,
  "msg": "ok",
  "data": {
    "prizeCode": "PZ20261211143025K7M3",
    "prizeName": "蓝牙耳机",
    "winners": [
      { "number": "33", "peopleCode": "EMP001", "peopleName": "张三", "round": 1 },
      { "number": "108", "peopleCode": "EMP004", "peopleName": "赵六", "round": 2 },
      { "number": "57", "peopleCode": "EMP002", "peopleName": "李四", "round": 3 }
    ],
    "prizeNum": 0
  }
}
```

---

## 接入注意事项

1. **所有请求都是 POST**，不要用 PUT/DELETE。
2. 列表接口的 `enable`、绑定活动与构建抽奖人数接口的 `prizeCode`/`activityCode` 是 **URL query 参数**，其余写操作是 JSON body。
3. 路径参数（`id`/`code`）直接拼在 URL 上，特殊字符建议前端做一次 `encodeURIComponent`。
4. 错误处理统一按 `code !== 0` 处理，`msg` 可直接 toast 给用户。**唯一例外**：「绑定活动」冲突时 `data` 不为 `null`（带占用活动信息），前端需单独判断处理。
5. `enable` 是布尔值不是数字；时间字段是 ISO 字符串带 `T`。
6. 新增请求**别传** `addTime`/`updateTime`，传了也会被后端覆盖；新增**不传** `prizeCode` 即可拿到自动编码。
7. `activityCode` 绑定关系只能通过「绑定活动」接口建立，普通更新接口传该字段会被忽略。
