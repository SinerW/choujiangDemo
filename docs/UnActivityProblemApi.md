# 问卷活动问题管理 REST API 文档

> 模块：抽奖系统 - 问卷活动问题配置（un_activity_problem 表）
> 基础路径：`/api/admin/unActivityProblem`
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

## 数据模型：UnActivityProblem

| 字段 | 类型 | 说明 |
|---|---|---|
| `id` | number | 主键 |
| `problemCode` | string | 问题编码（唯一，有索引；**新增不传时后端自动生成**，前缀 `UNPR`，如 `UNPR20261213160000K7M3`） |
| `problemSignCode` | string | 问题标识码，统计用（**新增不传时后端自动生成**，前缀 `UNS`；同码允许多条，不做唯一校验） |
| `activityCode` | string | 活动编码（新增必填，关联 activity.ActivityCode，限问卷类活动） |
| `problemName` | string | 问题名称（题干，**新增必填**） |
| `problemNum` | number | 问题答案数量（可空，不能为负；**int 数字类型**，不是字符串） |
| `problemNo` | number | 问题顺序（可空，不能为负；**按活动查题时按此字段升序返回**） |
| `enable` | boolean | 是否启用：`true` 启用 / `false` 禁用（**新增不传默认 `true`**） |
| `addTime` | string | 创建时间，**后端维护，前端只读** |
| `updateTime` | string | 最近修改时间，**后端维护，前端只读** |

### 字段格式约定

- 时间字段格式为 ISO：`"2026-12-13T16:00:00"`（注意中间有 `T`），前端格式化展示时自行处理
- `enable` 是 **JSON 布尔值**（`true`/`false`），不是 0/1，不要传数字
- `problemNo` 是题目顺序号，问卷端拉题按它升序排列，建议同一活动下不重号（暂未强制校验）

---

## 接口列表

### 1. 新增问卷问题

- **POST** `/api/admin/unActivityProblem`
- **Body**：`application/json`

```json
{
  "activityCode": "ACT20261213100000X8K2",
  "problemName": "您对本次年会的满意度？",
  "problemNum": 4,
  "problemNo": 1,
  "enable": true
}
```

> `problemCode`/`problemSignCode` 不传由后端生成（标识码用于统计，同码允许多条）；`enable` 不传默认启用。

- **校验规则**（不通过返回 `code: 1`）：
  - `activityCode`、`problemName` 必填
  - `problemNo`/`problemNum` 可传，传了不能是负数
  - 问题编码重复会失败（后端校验）
- **返回**：`data` 为新增成功后的完整对象（含 id、生成的编码、时间戳）

```json
{
  "code": 0,
  "msg": "ok",
  "data": {
    "id": 1,
    "problemCode": "UNPR20261213160000K7M3",
    "activityCode": "ACT20261213100000X8K2",
    "problemName": "您对本次年会的满意度？",
    "problemNum": 4,
    "problemNo": 1,
    "enable": true,
    "addTime": "2026-12-13T16:00:00",
    "updateTime": "2026-12-13T16:00:00"
  }
}
```

---

### 2. 问题列表

- **POST** `/api/admin/unActivityProblem/list`
- **Query 参数**（注意：enable 在 URL 上，不在 body 里）：

| 参数 | 必填 | 说明 |
|---|---|---|
| `enable` | 否 | `true`=只查启用的，`false`=只查禁用的；不传查全部 |

- 示例：`POST /api/admin/unActivityProblem/list?enable=true` 或 `POST /api/admin/unActivityProblem/list`
- 传了 `true`/`false` 以外的值会返回 `code: 1`，msg 为 `enable 参数需为 true/false`
- **返回**：`data` 为 UnActivityProblem 数组（按 id 倒序，新问题在前）

---

### 3. 按活动查题目列表（问卷端拉题用）

- **POST** `/api/admin/unActivityProblem/activity/{code}`
- **路径参数**：`code` - 活动编码
- **返回**：`data` 为该活动的题目数组，**按 `problemNo` 升序排列**（同序号按 id 兜底）；无题目时返回**空数组**，不算错误

---

### 4. 按问题编码查询

- **POST** `/api/admin/unActivityProblem/code/{code}`
- **路径参数**：`code` - 问题编码（如 `UNPR20261213160000K7M3`）
- **返回**：`data` 为单个对象；不存在返回 `code: 1`

---

### 5. 问题详情

- **POST** `/api/admin/unActivityProblem/{id}`
- **路径参数**：`id` - 问题主键
- **返回**：`data` 为单个对象；id 不存在返回 `code: 1`

---

### 6. 更新问题

- **POST** `/api/admin/unActivityProblem/{id}/update`
- **Body**：`application/json`（**部分更新**：只传需要改的字段，未传的字段不会被覆盖）

```json
{
  "problemName": "您对本次年会的整体满意度？",
  "problemNo": 2,
  "enable": true
}
```

- **校验规则**：`problemNo` 传了不能是负数；`problemCode` 传了会和别的问题查重
- **关闭本题**：`enable` 置 `false` 时后端在**更新成功后**自动统计该题得票并**落库** `un_people_problem_result`：以该活动关联员工名单为基准每人一行（**0 票也落库**），答案里出现但不在名单的编码按脏数据告警后照常计入；`ResultCount` 为各名次票数 `||` 拼接（`第一名票数||第二名票数||…`），名次数以本题 `problemNum` 为上限；重复触发（再次禁用）会清本题旧行重算，结果刷新为最新；更新失败（如编码冲突）不会落库；落库完成后通过 WebSocket 把**个人得票**定向推送给在线的活动成员（消息类型 `PROBLEM_RESULT`，见接口 11）
- **注意**：`addTime` 不允许修改（传了也会被忽略）；`updateTime` 由后端自动刷新
- **返回**：`data` 为更新后的完整对象；id 不存在返回 `code: 1`

---

### 7. 删除问题

- **POST** `/api/admin/unActivityProblem/{id}/delete`
- **路径参数**：`id` - 问题主键
- **返回**：`data` 为 `null`，`code: 0` 即删除成功；id 不存在返回 `code: 1`

```json
{ "code": 0, "msg": "ok", "data": null }
```

---

### 8. 关闭问卷

- **POST** `/api/admin/unActivityProblem/close/{code}`
- **路径参数**：`code` - **活动编码**（问卷所属 activity 表的 `ActivityCode`，如 `ACT20261213100000X8K2`）
- **作用**：把当前时间写入该活动的 `endTime`（activity 表）。关闭后，该活动下所有题目的答题提交与答案修改（unProblemPeople 新增/更新）一律拒绝
- **返回**：`data` 为该问卷的**得票统计预览**数组（关闭即统计，暂未落库）：每行 = 某员工在某题的得票情况，`resultCount` 为各名次票数按 `||` 拼接（`第一名票数||第二名票数||第三名票数…`，与投票记录同风格）；题内按总票数降序；活动编码不存在返回 `code: 1`

```json
{
  "code": 0,
  "msg": "ok",
  "data": [
    { "activityCode": "ACT20261213100000X8K2", "problemCode": "UNPR20261213160000K7M3", "peopleCode": "EMP001", "resultCount": "2||1||0" }
  ]
}
```

- **统计口径**：答案串按 `||` 分隔，位置即名次（第一段=第一名）；每题名次数以该题 `problemNum` 为上限，答案里多出来的位次按脏数据告警并忽略；`enable=false` 的答题记录当前也计入；统计结果只包含得过票的员工（无人作答的题不产生行）
- **落库口径差异**：本接口（活动级关闭）统计**只算预览不落库**，且只含得过票的员工；单题禁用（接口 6，`enable=false`）统计会**落库** `un_people_problem_result`，以活动关联员工名单为基准行、0 票也生成一行
- **注意**：关闭不校验活动开始时间（活动还没开始也允许直接关闭）；重复调用会把 `endTime` 刷新为最新调用时间并重新统计，幂等无害

---

### 9. 推送当前问卷题（WebSocket 广播）

- **POST** `/api/admin/unActivityProblem/push/problem`
- **Body**：`application/json`（只需 `problemCode`，其余字段传了会被忽略）

```json
{ "problemCode": "UNPR20261213160000K7M3" }
```

- **作用**：向**所有在线**小程序 WebSocket 用户广播一条 `PROBLEM_START` 消息，告知现在要填写的题目；不在线的用户收不到（不做离线补偿，用户连上后可走接口 3 自己拉题）
- **校验规则**：`problemCode` 必填；编码不存在返回 `code: 1`
- **返回**：`data` 为回库反查后的题目完整对象（广播内容以后端库里的数据为准，不是前端传的）

```json
{
  "code": 0,
  "msg": "ok",
  "data": { "id": 1, "problemCode": "UNPR20261213160000K7M3", "activityCode": "ACT20261213100000X8K2", "problemName": "您对本次年会的满意度？", "problemNum": 4, "problemNo": 1, "enable": true, "addTime": "2026-12-13T16:00:00", "updateTime": "2026-12-13T16:00:00" }
}
```

- **小程序端收到的 WebSocket 消息**（端点 `ws://host:8080/ws?token=xxx`）：

```json
{
  "type": "PROBLEM_START",
  "awardId": null,
  "data": {
    "activityCode": "ACT20261213100000X8K2",
    "problemCode": "UNPR20261213160000K7M3",
    "problemName": "您对本次年会的满意度？",
    "problemNo": 1,
    "problemNum": 4
  }
}
```

- **补发机制**：推送成功后，后端会把该题记录为"当前题"。任何用户**在此之后才建立 WebSocket 连接**（晚登录/断线重连）都会在握手成功后立刻收到一次同样的 `PROBLEM_START` 补发，无需管理端重复操作；重复调用本接口即为手动重推（覆盖当前题）
- **当前题清除**：调用接口 8（`close/{活动编码}`）关闭问卷后"当前题"被清空，此后新连接用户不再收到补发
- **小程序端注意**：断线重连会触发补发，客户端按 `problemCode` 去重（已展示/已作答的题不再重复 toast），避免重连时重复打扰

---

### 10. 大屏看板：各名次获胜员工（并列制）

- **POST** `/api/admin/unProblemPeople/count/console`（注意基路径是 unProblemPeople）
- **Body**：`application/json`

```json
{ "problemCode": "UNPR20261213160000K7M3" }
```

- **作用**：本题每个名次（第一名、第二名、第三名…）的获胜员工
- **并列规则**：某名次上得票**并列最高**的所有员工**共同当选**——`winners` 里同名次返回多条（`rank` 重复、`votes` 相同），按员工编码字典序排列。前端按 `rank` 分组渲染即可（如"第一名：EMP001、EMP002"）
- **排除规则**：名次获胜者（**含并列当选的**）在**后续所有名次不再参选**（每人最多占一个名次），依次类推
- **无人获奖**：某名次剩余候选全部 0 票时，该名次 `peopleCode` 返回 `null`（不给 0 票的人"发奖"，`votes` 为 0，占位保持每名次至少一条）
- **数据源**：优先读落库统计结果（题目禁用/接口 6 `enable=false` 时生成），**未落库时实时计算返回（不写库）**，投票进行中调用也能拿到正确数值
- **返回**（示例含"第一名两人并列、第三名无人获奖"）：

```json
{
  "code": 0,
  "msg": "ok",
  "data": {
    "problemCode": "UNPR20261213160000K7M3",
    "rankCount": 3,
    "winners": [
      { "rank": 1, "peopleCode": "EMP001", "votes": 5 },
      { "rank": 1, "peopleCode": "EMP002", "votes": 5 },
      { "rank": 2, "peopleCode": "EMP003", "votes": 3 },
      { "rank": 3, "peopleCode": null, "votes": 0 }
    ]
  }
}
```

- **注意**：抽奖加权因子（`PrizeNumberService` 的 ALL 因子）加票**不跟随并列制**——加票时每档票数需落到一个确定对象，仍按"同票字典序取唯一"裁决

---

### 11. 单人统计：某员工在本题各名次的得票数

- **POST** `/api/admin/unProblemPeople/count/people`
- **Body**：`application/json`

```json
{ "problemCode": "UNPR20261213160000K7M3", "peopleCode": "EMP001" }
```

- **作用**：查指定员工在本题所有名次上的得票数；**没得过票的名次返回 0**（员工不在活动名单/未作答/未统计时也全 0，不报错）
- **数据源**：同接口 10（优先落库，未落库实时算）
- **返回**：`votes` 为数组（下标 0 = 第一名），`resultCount` 为同数据的 `||` 拼接串（与结果表风格一致，前端任选其一用）

```json
{
  "code": 0,
  "msg": "ok",
  "data": {
    "problemCode": "UNPR20261213160000K7M3",
    "peopleCode": "EMP001",
    "rankCount": 3,
    "resultCount": "2||1||0",
    "votes": [2, 1, 0]
  }
}
```

- **小程序端对接**：小程序查个人得票请用**接口 12**（传 `openid`，进结果页主动查询）；本接口按 `peopleCode` 查询，保留给管理端/大屏使用。题目关闭落库后，后端仍会向在线成员逐个推送 WebSocket 消息（按各自 openId 反查人员编码、推送各自的得票）作为**即时提示**，小程序端可选订阅 `PROBLEM_RESULT` 做结果页自动刷新（漏收不影响正确性，进页查询天然兜底）：

```json
{
  "type": "PROBLEM_RESULT",
  "awardId": null,
  "data": {
    "problemCode": "UNPR20261213160000K7M3",
    "peopleCode": "EMP001",
    "rankCount": 3,
    "resultCount": "2||1||0",
    "votes": [2, 1, 0]
  }
}
```

---

### 12. 查自己的个人得票结果（小程序端）

- **POST** `/api/admin/unActivityProblem/result/my`
- **Body**：`application/json`（参数名 `openid` 小写，与 `/my`、`checkSign` 一致）

```json
{ "openid": "o6_bmjrPTlm6_2sgVt7hMZOPfL2M", "problemCode": "UNPR20261213160000K7M3" }
```

- **作用**：小程序**进入个人结果页时主动调用**，后端按登录态 `openid` 反查人员，返回本人本题各名次得票。个人结果的获取以本查询为准（进页即查、下拉刷新都调它），**不依赖 WebSocket 推送**——题目关闭后的 `PROBLEM_RESULT` 定向推送仅是在线即时提示，错过了也无妨，进页查询天然兜底
- **校验规则**：`openid`、`problemCode` 必填；openid 未绑定人员/不存在报 `人员不存在，openId: ...`，题目不存在报题目相关错误，均返回 `code: 1`
- **数据源**：与接口 11 同源同结构（优先落库、未落库实时算），**没得过票的名次返回 0**（不在名单/未作答/未统计也是全 0，不报错）
- **返回**：`data` 结构与接口 11 完全一致

```json
{
  "code": 0,
  "msg": "ok",
  "data": {
    "problemCode": "UNPR20261213160000K7M3",
    "peopleCode": "EMP001",
    "rankCount": 3,
    "resultCount": "2||1||0",
    "votes": [2, 1, 0]
  }
}
```

- **与接口 11 的区别**：仅身份入口不同——接口 11 传 `peopleCode`（管理端/大屏口径），本接口传 `openid`（小程序登录态，后端反查人员），查询口径与返回结构完全一致
- **小程序端建议**：进入结果页时调用本接口渲染数据；如需"题目关闭瞬间自动出结果"的体验，可再订阅 `PROBLEM_RESULT`（收到后用同一结构直接刷新页面），两者数据一致，任选或并用

---

## 接入注意事项

1. **所有请求都是 POST**，不要用 PUT/DELETE。
2. 列表接口的 `enable` 是 **URL query 参数**，其余写操作是 JSON body。
3. 按活动查题接口查不到时返回**空数组 `[]`** 且 `code: 0`，不算错误；前端渲染问卷按返回顺序展示即可（已按 `problemNo` 排好）。
4. 路径参数（`id`/`code`）直接拼在 URL 上，特殊字符建议前端做一次 `encodeURIComponent`。
5. 错误处理统一按 `code !== 0` 处理，`msg` 可直接 toast 给用户。
6. `enable` 是布尔值不是数字；时间字段是 ISO 字符串带 `T`。
7. 新增请求**别传** `addTime`/`updateTime`，传了也会被后端覆盖；新增**不传** `problemCode` 即可拿到自动编码。
8. 题型（单选/多选）字段已随表结构调整移除，历史请求体里的 `isRadio` 传了也会被忽略。
9. 问卷通过 `close/{活动编码}` 关闭后（activity 表 `endTime` 早于当前时间），该活动下所有题目的**答题新增与修改**都会返回 `code: 1`，msg 为 `问卷所属活动已结束: {活动编码}，结束时间 ...`；管理端仍可查题、查答题记录、删历史数据（删除不受限）。
