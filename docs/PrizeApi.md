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

## 接入注意事项

1. **所有请求都是 POST**，不要用 PUT/DELETE。
2. 列表接口的 `enable` 是 **URL query 参数**，其余写操作是 JSON body。
3. 路径参数（`id`/`code`）直接拼在 URL 上，特殊字符建议前端做一次 `encodeURIComponent`。
4. 错误处理统一按 `code !== 0` 处理，`msg` 可直接 toast 给用户。
5. `enable` 是布尔值不是数字；时间字段是 ISO 字符串带 `T`。
6. 新增请求**别传** `addTime`/`updateTime`，传了也会被后端覆盖；新增**不传** `prizeCode` 即可拿到自动编码。
