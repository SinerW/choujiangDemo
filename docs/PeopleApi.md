# 人员管理 REST API 文档

> 模块：抽奖系统 - 人员管理（People 表）
> 基础路径：`/api/admin/people`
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

## 数据模型：People

| 字段 | 类型 | 说明 |
|---|---|---|
| `id` | number | 主键 |
| `peopleCode` | string | 员工编码（唯一，有索引；新增不传时后端自动生成） |
| `peopleName` | string | 员工姓名（新增必填） |
| `peopleType` | number | 员工类型：`0` 员工 / `1` 访客 / `2` 老板 |
| `peopleCom` | number | 部门：`0` 研发部 / `1` 商务部 / `2` 财务部门 / `4` 总经办（注意没有 3） |
| `peopleOpenId` | string | 小程序 openId（登录态关联字段，一般由后端绑定，前端管理页可不传） |
| `startTime` | string / null | 入职时间（ISO 格式如 `"2020-05-01T09:00:00"`，注意中间有 `T`；可空：访客通常为 `null`；`START` 抽奖因子按它分档加票，见 PrizeFactorApi.md） |

### 枚举对照表（前端下拉框可直接使用）

**peopleType**

| 值 | 含义 |
|---|---|
| 0 | 员工 |
| 1 | 访客 |
| 2 | 老板 |

**peopleCom**

| 值 | 含义 |
|---|---|
| 0 | 研发部 |
| 1 | 商务部 |
| 2 | 财务部门 |
| 4 | 总经办 |

---

## 接口列表

### 1. 新增人员

- **POST** `/api/admin/people`
- **Body**：`application/json`

```json
{
  "peopleCode": "EMP001",
  "peopleName": "张三",
  "peopleType": 0,
  "peopleCom": 0,
  "peopleOpenId": "可选，小程序openId",
  "startTime": "可选，入职时间 ISO 格式"
}
```

- **校验规则**（不通过返回 `code: 1`）：
  - `peopleName` 必填
  - `peopleCode` 可不传，**不传时后端自动生成**（员工前缀 `EMP`、访客前缀 `VST`、老板前缀 `BOSS`，格式如 `EMP20261211143025K7M3`）
  - `peopleType` 可传，传了必须是 0/1/2
  - `peopleCom` 可传，传了必须是 0/1/2/4
  - `startTime` 可传，ISO 格式字符串（如 `"2020-05-01T09:00:00"`）；访客通常不传
  - 员工编码重复会失败（后端校验）
- **返回**：`data` 为新增成功后的完整 People 对象（含 id）

```json
{
  "code": 0,
  "msg": "ok",
  "data": { "id": 1, "peopleCode": "EMP001", "peopleName": "张三", "peopleType": 0, "peopleCom": 0, "peopleOpenId": null, "startTime": "2020-05-01T09:00:00" }
}
```

---

### 2. 人员列表

- **POST** `/api/admin/people/list`
- **Query 参数**（注意：type 在 URL 上，不在 body 里）：

| 参数 | 必填 | 说明 |
|---|---|---|
| `type` | 否 | 0=只查员工，1=只查访客，2=只查老板；不传查全部 |

- 示例：`POST /api/admin/people/list?type=0` 或 `POST /api/admin/people/list`
- **返回**：`data` 为 People 数组

```json
{
  "code": 0,
  "msg": "ok",
  "data": [
    { "id": 1, "peopleCode": "EMP001", "peopleName": "张三", "peopleType": 0, "peopleCom": 0, "peopleOpenId": null, "startTime": "2020-05-01T09:00:00" }
  ]
}
```

---

### 3. 人员详情

- **POST** `/api/admin/people/{id}`
- **路径参数**：`id` - 人员主键
- **返回**：`data` 为单个 People 对象；id 不存在返回 `code: 1`

---

### 4. 按员工编码查询

- **POST** `/api/admin/people/code/{code}`
- **路径参数**：`code` - 员工编码（如 `EMP001`）
- **返回**：`data` 为单个 People 对象；不存在返回 `code: 1`

---

### 5. 按 openId 查询

- **POST** `/api/admin/people/openid/{openid}`
- **路径参数**：`openid` - 小程序 openId
- **用途**：抽奖场景下，用登录态换人员信息
- **返回**：`data` 为单个 People 对象；不存在返回 `code: 1`

---

### 6. 更新人员

- **POST** `/api/admin/people/{id}/update`
- **Body**：`application/json`（**部分更新**：只传需要改的字段，未传的字段不会被覆盖）

```json
{
  "peopleName": "李四",
  "peopleCom": 1,
  "startTime": "2021-03-15T09:00:00"
}
```

- **校验规则**：`peopleType`/`peopleCom` 传了才校验取值合法性，同新增
- **注意**：`startTime`/`peopleOpenId` 这类可空字段遵循"未传不覆盖"口径，**传 `null` 无法清空**（JSON 里传 `null` 等同未传）；如需清空入职时间目前只能后端处理
- **返回**：`data` 为更新后的完整 People 对象；id 不存在返回 `code: 1`

---

### 7. 删除人员

- **POST** `/api/admin/people/{id}/delete`
- **路径参数**：`id` - 人员主键
- **返回**：`data` 为 `null`，`code: 0` 即删除成功；id 不存在返回 `code: 1`

```json
{ "code": 0, "msg": "ok", "data": null }
```

---

## 接入注意事项

1. **所有请求都是 POST**，不要用 PUT/DELETE。
2. 列表接口的 `type` 是 **URL query 参数**，其余写操作是 JSON body。
3. 路径参数（`id`/`code`/`openid`）直接拼在 URL 上，特殊字符建议前端做一次 `encodeURIComponent`。
4. 错误处理统一按 `code !== 0` 处理，`msg` 可直接 toast 给用户。
5. 部门枚举**没有 3**（0/1/2/4），前端写死枚举时注意。
