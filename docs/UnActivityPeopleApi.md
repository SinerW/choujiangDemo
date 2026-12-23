# 活动人员关联 REST API 文档

> 模块：抽奖系统 - 活动人员关联（un_activity_people 表）
> 基础路径：`/api/admin/unActivityPeople`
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

## 数据模型：UnActivityPeople

| 字段 | 类型 | 说明 |
|---|---|---|
| `id` | number | 主键 |
| `unCode` | string | 关联编码（有索引；**新增不传时后端自动生成**，前缀 `UN`，如 `UN20261213150000K7M3`；同码允许多条） |
| `activityCode` | string | 活动编码（新增必填，关联 activity.ActivityCode） |
| `peopleCode` | string | 员工编码（新增必填，关联 people.PeopleCode） |
| `enable` | boolean | 是否启用：`true` 启用 / `false` 禁用（**新增不传默认 `true`**） |
| `sign` | boolean | 签到：`true` 已签到 / `false` 未签到（**新增不传默认 `false`**） |
| `createTime` | string | 创建时间，**后端维护，前端只读** |

### 字段格式约定

- **同一活动同一人只能关联一次**：`activityCode + peopleCode` 组合重复会失败
- 时间字段格式为 ISO：`"2026-12-13T15:30:25"`（注意中间有 `T`）
- `enable`/`sign` 是 **JSON 布尔值**（`true`/`false`），不是 0/1，不要传数字
- 想改某条关联的活动/人员（换绑）：**不支持 update 修改**，请删除后重新关联

---

## 接口列表

### 1. 新增关联

- **POST** `/api/admin/unActivityPeople`
- **Body**：`application/json`

```json
{
  "activityCode": "ACT20261213100000X8K2",
  "peopleCode": "EMP001",
  "unCode": "UN20261213001"
}
```

> `unCode` 不传由后端自动生成（前缀 `UN`）；`enable` 不传默认 `true`；`sign` 不传默认 `false`（未签到）。

- **校验规则**（不通过返回 `code: 1`）：
  - `activityCode`、`peopleCode` 必填
  - 同一 `activityCode + peopleCode` 组合已存在会失败，msg 为 `该人员已在活动中: {活动编码} / {员工编码}`
- **返回**：`data` 为新增成功后的完整关联对象（含 id、默认值、创建时间）

```json
{
  "code": 0,
  "msg": "ok",
  "data": {
    "id": 1,
    "unCode": "UN20261213001",
    "activityCode": "ACT20261213100000X8K2",
    "peopleCode": "EMP001",
    "enable": true,
    "sign": false,
    "createTime": "2026-12-13T15:30:25"
  }
}
```

---

### 2. 关联列表

- **POST** `/api/admin/unActivityPeople/list`
- **Query 参数**（注意：enable 在 URL 上，不在 body 里）：

| 参数 | 必填 | 说明 |
|---|---|---|
| `enable` | 否 | `true`=只查启用的，`false`=只查禁用的；不传查全部 |

- 示例：`POST /api/admin/unActivityPeople/list?enable=true` 或 `POST /api/admin/unActivityPeople/list`
- 传了 `true`/`false` 以外的值会返回 `code: 1`，msg 为 `enable 参数需为 true/false`
- **返回**：`data` 为 UnActivityPeople 数组（按 id 倒序）

---

### 3. 按活动查参与人（最常用）

- **POST** `/api/admin/unActivityPeople/activity/{code}`
- **路径参数**：`code` - 活动编码
- **Query 参数**（可选，在 URL 上）：

| 参数 | 必填 | 说明 |
|---|---|---|
| `sign` | 否 | `true`=只看已签到，`false`=只看未签到；不传查全部 |
| `enable` | 否 | `true`=只看启用人员，`false`=只看禁用人员；不传查全部 |

- 示例：`POST /api/admin/unActivityPeople/activity/ACT001`、`POST /api/admin/unActivityPeople/activity/ACT001?sign=false`（查未签到的，现场催签常用）、`POST /api/admin/unActivityPeople/activity/ACT001?enable=true`（只看启用人员，多个参数可组合如 `?sign=false&enable=true`）
- 传了 `true`/`false` 以外的值会返回 `code: 1`，msg 为 `sign 参数需为 true/false` 或 `enable 参数需为 true/false`
- **返回**：`data` 为该活动下全部关联记录数组（按 id 倒序）；无记录时返回**空数组**，不算错误

---

### 4. 按员工查参与的活动

- **POST** `/api/admin/unActivityPeople/people/{code}`
- **路径参数**：`code` - 员工编码
- **返回**：`data` 为该员工参与的全部关联记录数组；无记录时返回空数组

---

### 5. 按关联编码查询

- **POST** `/api/admin/unActivityPeople/un/{unCode}`
- **路径参数**：`unCode` - 关联编码（走 idx_1 索引）
- **返回**：`data` 为匹配的关联记录**数组**（unCode 不保证唯一，可能多条）；无记录时返回空数组

---

### 6. 关联详情

- **POST** `/api/admin/unActivityPeople/{id}`
- **路径参数**：`id` - 关联记录主键
- **返回**：`data` 为单条关联对象；id 不存在返回 `code: 1`

---

### 7. 更新关联

- **POST** `/api/admin/unActivityPeople/{id}/update`
- **Body**：`application/json`（**部分更新**：只传需要改的字段，未传的字段不会被覆盖）

```json
{
  "unCode": "UN20261213002",
  "enable": false,
  "sign": true
}
```

- **只允许改这 3 个字段**：`unCode`、`enable`、`sign`
- **注意**：`activityCode`、`peopleCode`、`createTime` 传了也会被忽略——换绑活动/人员请走"删除 + 重新关联"
- **返回**：`data` 为更新后的完整关联对象；id 不存在返回 `code: 1`

---

### 8. 签到（按 id 直接签）

- **POST** `/api/admin/unActivityPeople/{id}/sign`
- **路径参数**：`id` - 关联记录主键
- **说明**：把该条记录的 `sign` 置为 `true`；**重复签到会失败**，msg 为 `该人员已签到: {员工编码}`
- **返回**：`data` 为签到后的完整关联对象

```json
{
  "code": 0,
  "msg": "ok",
  "data": {
    "id": 1,
    "unCode": "UN20261213001",
    "activityCode": "ACT20261213100000X8K2",
    "peopleCode": "EMP001",
    "enable": true,
    "sign": true,
    "createTime": "2026-12-13T15:30:25"
  }
}
```

---

### 9. 生成签到二维码（token）

- **POST** `/api/admin/unActivityPeople/sign/qrcode`
- **Body**：`application/json`

```json
{
  "activityCode": "ACT20261213100000X8K2",
  "peopleCode": "EMP001"
}
```

- **说明**：签发扫码签到 token。**后端不产二维码图片**，前端拿返回的 `token` 自行渲染二维码，扫码方扫到 token 后调第 10 节接口核销
- **校验规则**（不通过返回 `code: 1`）：
  - `activityCode`、`peopleCode` 必填
  - 该人员必须是本活动的关联人员，否则 msg 为 `该人员不在活动中: {活动编码} / {员工编码}`
- **规则**：
  - **一人一码**：同一人重复生成时旧 token 立即作废，同一时刻只有一个有效码
  - **有效期 3 分钟**（180 秒），过期作废，需重新生成
- **返回**：`data` 为 `{ token, expireSeconds }`；`expireSeconds` 供前端做二维码倒计时展示

```json
{
  "code": 0,
  "msg": "ok",
  "data": {
    "token": "5f8a9c6e2b1d4a3f8e7c6d5b4a3f2e1d",
    "expireSeconds": 180
  }
}
```

---

### 10. 扫码核销签到

- **POST** `/api/admin/unActivityPeople/sign/byToken`
- **Body**：`application/json`

```json
{ "token": "5f8a8c6e2b1d4a3f8e7c6d5b4a3f2e1d", "openid": "oXyz1234567890" }
```

> 注意：字段名是**小写 `openid`**（与微信侧命名一致），传 `openId` 会报 `openId 不能为空`。

- **说明**：扫码方扫第 9 节生成的二维码拿到 token 后，凭 token 完成签到，效果等价于第 8 节（`sign` 置为 `true`）；同时后端会把 `openId` 绑定到该员工编码对应的 `people` 表记录（`PeopleOpenId` 字段），用于后续微信登录态与人员关联
- **校验规则**（不通过返回 `code: 1`）：
  - `token` 必填；`openId` 必填（扫码人微信 openId）
  - token 无效 / 已过期 / 已被核销：**统一**返回 msg `签到码无效或已过期，请重新生成`（token 是一次性的，核销即焚，防止截图重放重复签到）
  - 该人已不在活动中（关联被删）：msg 为 `该人员不在活动中: {活动编码} / {员工编码}`
  - `openId` 已绑定到其他人员：msg 为 `该微信已绑定其他人员: {员工编码}`
  - 该人已签到：msg 为 `该人员已签到: {员工编码}`（此时 openId 绑定仍会生效，重复绑同一值无影响）
- **返回**：`data` 为签到后的完整关联对象（同第 8 节返回示例）

---

### 11. 删除关联

- **POST** `/api/admin/unActivityPeople/{id}/delete`
- **路径参数**：`id` - 关联记录主键
- **返回**：`data` 为 `null`，`code: 0` 即删除成功；id 不存在返回 `code: 1`

```json
{ "code": 0, "msg": "ok", "data": null }
```

---

### 12. 校验是否已签到

- **POST** `/api/admin/unActivityPeople/checkSign`
- **Body**：`application/json`

```json
{ "openid": "oXyz1234567890" }
```

- **说明**：判断**当前微信用户**在"当前进行中的活动"里是否已签到（前端扫码页静默调用，`silent: true`）。**长期有效**，不依赖第 9 节那个 3 分钟寿命的签到 token
  - "进行中的活动" = 活动 `enable=true` 且当前时间落在 `BeginTime ~ EndTime` 窗口内（窗口字段为空视为该侧不设限）
- **校验规则**（不通过返回 `code: 1`）：
  - `openid` 必填
  - 当前没有进行中的活动：msg 为 `当前没有进行中的活动`
  - 同时有多个进行中的活动：msg 为 `当前有多个进行中的活动，无法定位签到活动`
- **返回**：`data` 为 `{ signed, activityCode, peopleCode }`
  - `signed`：该微信用户（openid 绑定的人员）在该活动中是否已签到
  - `activityCode`：命中的进行中活动编码
  - `peopleCode`：openid 绑定的人员编码；**微信未绑定任何人员 / 人员不在该活动时为 `null`，此时 `signed=false`，不算错误**

```json
{ "code": 0, "msg": "ok", "data": { "signed": true, "activityCode": "ACT20261213100000X8K2", "peopleCode": "EMP001" } }
```

---

## 接入注意事项

1. **所有请求都是 POST**，不要用 PUT/DELETE。
2. 列表接口的 `enable` 是 **URL query 参数**，其余写操作是 JSON body。
3. 维度查询接口（按活动/按人/按关联编码）查不到时返回**空数组 `[]`** 且 `code: 0`，不算错误，前端注意区分"空列表"与"请求失败"。
4. 路径参数直接拼在 URL 上，特殊字符建议前端做一次 `encodeURIComponent`。
5. 错误处理统一按 `code !== 0` 处理，`msg` 可直接 toast 给用户。
6. `enable`/`sign` 都是布尔值不是数字；签到走专用接口（自带防重复），不要自己调 `/update` 传 `sign`。两种签到方式：后台管理直接签用 `/sign`（第 8 节）；现场扫码用 `/sign/qrcode` 生成 + `/sign/byToken` 核销（第 9/10 节）。判断用户是否已签到用 `/checkSign`（第 12 节，按 openid 长期查询）。
7. 扫码签到 token 是**内存态**（服务重启即全部失效）且一次性消费，前端倒计时到 0 或核销失败提示"无效或已过期"时，重新调 `/sign/qrcode` 生成新码即可，无需其他处理。
7. 新增请求**别传** `createTime`，传了也会被后端覆盖；`unCode` 不传即拿自动编码（前缀 `UN`）；想换绑活动/人员走"删除 + 重新关联"。
