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
| `problemNum` | string | 问题答案/选项配置内容（长文本，可空；语义以业务为准） |
| `problemNo` | number | 问题顺序（可空，不能为负；**按活动查题时按此字段升序返回**） |
| `isRadio` | boolean | 是否单选：`true` 单选 / `false` 多选（**新增不传默认 `true`**） |
| `enable` | boolean | 是否启用：`true` 启用 / `false` 禁用（**新增不传默认 `true`**） |
| `addTime` | string | 创建时间，**后端维护，前端只读** |
| `updateTime` | string | 最近修改时间，**后端维护，前端只读** |

### 字段格式约定

- 时间字段格式为 ISO：`"2026-12-13T16:00:00"`（注意中间有 `T`），前端格式化展示时自行处理
- `isRadio`/`enable` 是 **JSON 布尔值**（`true`/`false`），不是 0/1，不要传数字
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
  "problemNum": "非常满意|满意|一般|不满意",
  "problemNo": 1,
  "isRadio": true,
  "enable": true
}
```

> `problemCode`/`problemSignCode` 不传由后端生成（标识码用于统计，同码允许多条）；`isRadio` 不传默认单选；`enable` 不传默认启用。

- **校验规则**（不通过返回 `code: 1`）：
  - `activityCode`、`problemName` 必填
  - `problemNo` 可传，传了不能是负数
  - `isRadio` 可传，不传默认 `true`（单选）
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
    "problemNum": "非常满意|满意|一般|不满意",
    "problemNo": 1,
    "isRadio": true,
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
  "isRadio": false,
  "enable": true
}
```

- **校验规则**：`problemNo` 传了不能是负数；`problemCode` 传了会和别的问题查重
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

## 接入注意事项

1. **所有请求都是 POST**，不要用 PUT/DELETE。
2. 列表接口的 `enable` 是 **URL query 参数**，其余写操作是 JSON body。
3. 按活动查题接口查不到时返回**空数组 `[]`** 且 `code: 0`，不算错误；前端渲染问卷按返回顺序展示即可（已按 `problemNo` 排好）。
4. 路径参数（`id`/`code`）直接拼在 URL 上，特殊字符建议前端做一次 `encodeURIComponent`。
5. 错误处理统一按 `code !== 0` 处理，`msg` 可直接 toast 给用户。
6. `isRadio`/`enable` 都是布尔值不是数字；时间字段是 ISO 字符串带 `T`。
7. 新增请求**别传** `addTime`/`updateTime`，传了也会被后端覆盖；新增**不传** `problemCode` 即可拿到自动编码。
8. 多选题记得显式传 `"isRadio": false`，不传一律按单选处理。
