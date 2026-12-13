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

### 8. 签到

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

### 9. 删除关联

- **POST** `/api/admin/unActivityPeople/{id}/delete`
- **路径参数**：`id` - 关联记录主键
- **返回**：`data` 为 `null`，`code: 0` 即删除成功；id 不存在返回 `code: 1`

```json
{ "code": 0, "msg": "ok", "data": null }
```

---

## 接入注意事项

1. **所有请求都是 POST**，不要用 PUT/DELETE。
2. 列表接口的 `enable` 是 **URL query 参数**，其余写操作是 JSON body。
3. 维度查询接口（按活动/按人/按关联编码）查不到时返回**空数组 `[]`** 且 `code: 0`，不算错误，前端注意区分"空列表"与"请求失败"。
4. 路径参数直接拼在 URL 上，特殊字符建议前端做一次 `encodeURIComponent`。
5. 错误处理统一按 `code !== 0` 处理，`msg` 可直接 toast 给用户。
6. `enable`/`sign` 都是布尔值不是数字；签到优先用专用接口 `/sign`（自带防重复），不要自己调 `/update` 传 `sign`。
7. 新增请求**别传** `createTime`，传了也会被后端覆盖；`unCode` 不传即拿自动编码（前缀 `UN`）；想换绑活动/人员走"删除 + 重新关联"。
