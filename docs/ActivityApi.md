# 活动管理 REST API 文档

> 模块：抽奖系统 - 活动管理（activity 表）
> 基础路径：`/api/admin/activity`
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

## 数据模型：Activity

| 字段 | 类型 | 说明 |
|---|---|---|
| `id` | number | 主键 |
| `activityCode` | string | 活动编码（唯一，有索引；**新增不传时后端自动生成**，前缀 `ACT`，如 `ACT20261213100000X8K2`） |
| `activityName` | string | 活动名称（新增必填） |
| `beginTime` | string | 活动开始时间，可传可不传 |
| `endTime` | string | 活动结束时间，可传可不传 |
| `enable` | boolean | 是否启用：`true` 启用 / `false` 禁用（**新增不传默认 `true`**） |
| `activityType` | number | 活动类型：`0` 普通活动 / `1` 问卷活动 / `2` 抽奖活动（可传可不传，不传为空） |
| `auto` | boolean | 开奖方式：`true` 自动 / `false` 手动（**新增不传默认 `false`**） |
| `prizes` | array | 绑定的奖品列表（**后端组装，前端只读，不传**）：仅活动列表接口对 `activityType = 2` 的抽奖活动填充，元素为完整 Prize 对象（字段见 PrizeApi.md），普通/问卷活动该字段为 `null` |

### 字段格式约定

- 时间字段格式为 ISO：`"2026-12-20T18:00:00"`（注意中间有 `T`），前端格式化展示时自行处理
- `enable` 是 **JSON 布尔值**（`true`/`false`），不是 0/1，不要传数字
- `auto` 同样是 JSON 布尔值，不是 0/1
- 传时间时若 `beginTime` 晚于 `endTime`，新增/更新都会失败

---

## 接口列表

### 1. 新增活动

- **POST** `/api/admin/activity`
- **Body**：`application/json`

```json
{
  "activityName": "2026年会抽奖",
  "activityType": 2,
  "beginTime": "2026-12-20T18:00:00",
  "endTime": "2026-12-20T21:00:00",
  "enable": true,
  "auto": false
}
```

> `activityCode` 不传由后端生成；要指定也可以传（如 `"ACT001"`），重复会失败。
> 时间不传也可以（如纯线下临时活动），传了则校验 begin <= end。

- **校验规则**（不通过返回 `code: 1`）：
  - `activityName` 必填
  - `beginTime`/`endTime` 可传，都传时开始时间不能晚于结束时间
  - `enable` 可传，不传默认 `true`
  - `auto` 可传，不传默认 `false`（手动）
  - `activityType` 可传，取值 `0`/`1`/`2`（`0` 普通活动、`1` 问卷活动、`2` 抽奖活动），不传为空
  - 活动编码重复会失败（后端校验）
- **返回**：`data` 为新增成功后的完整 Activity 对象（含 id、生成的编码）

```json
{
  "code": 0,
  "msg": "ok",
  "data": {
    "id": 1,
    "activityCode": "ACT20261213100000X8K2",
    "activityName": "2026年会抽奖",
    "beginTime": "2026-12-20T18:00:00",
    "endTime": "2026-12-20T21:00:00",
    "enable": true,
    "auto": false
  }
}
```

---

### 2. 活动列表

- **POST** `/api/admin/activity/list`
- **Query 参数**（注意：enable 在 URL 上，不在 body 里）：

| 参数 | 必填 | 说明 |
|---|---|---|
| `enable` | 否 | `true`=只查启用的，`false`=只查禁用的；不传查全部 |

- 示例：`POST /api/admin/activity/list?enable=true` 或 `POST /api/admin/activity/list`
- 传了 `true`/`false` 以外的值会返回 `code: 1`，msg 为 `enable 参数需为 true/false`
- **返回**：`data` 为 Activity 数组（按 id 倒序，新活动在前）；**抽奖活动（`activityType = 2`）会附带 `prizes` 数组**（该活动绑定的全部奖品，按 id 倒序；奖品被哪个活动占用由 PrizeApi.md 的「绑定活动」接口维护），普通/问卷活动 `prizes` 为 `null`

```json
{
  "code": 0,
  "msg": "ok",
  "data": [
    {
      "id": 3,
      "activityCode": "ACT20261213100000X8K2",
      "activityName": "2026年会抽奖",
      "beginTime": "2026-12-20T18:00:00",
      "endTime": "2026-12-20T21:00:00",
      "enable": true,
      "activityType": 2,
      "auto": false,
      "prizes": [
        {
          "id": 1,
          "prizeCode": "PZ20261211143025K7M3",
          "prizeName": "蓝牙耳机",
          "prizeNum": 5,
          "activityCode": "ACT20261213100000X8K2",
          "enable": true,
          "addTime": "2026-12-11T14:30:25",
          "updateTime": "2026-12-11T14:30:25"
        }
      ]
    },
    {
      "id": 2,
      "activityCode": "ACT20261213100001X9K3",
      "activityName": "问卷调查",
      "beginTime": null,
      "endTime": null,
      "enable": true,
      "activityType": 1,
      "auto": false,
      "prizes": null
    }
  ]
}
```

---

### 3. 活动详情

- **POST** `/api/admin/activity/{id}`
- **路径参数**：`id` - 活动主键
- **返回**：`data` 为单个 Activity 对象；id 不存在返回 `code: 1`

---

### 4. 按活动编码查询

- **POST** `/api/admin/activity/code/{code}`
- **路径参数**：`code` - 活动编码（如 `ACT20261213100000X8K2`）
- **返回**：`data` 为单个 Activity 对象；不存在返回 `code: 1`

---

### 5. 更新活动

- **POST** `/api/admin/activity/{id}/update`
- **Body**：`application/json`（**部分更新**：只传需要改的字段，未传的字段不会被覆盖）

```json
{
  "activityName": "2026年会抽奖（改）",
  "beginTime": "2026-12-20T18:30:00",
  "enable": false
}
```

- **校验规则**：`activityCode` 传了会和别的活动查重；时间窗口**合并库中原值后校验**——只传 `beginTime` 也会和库里已有的 `endTime` 比较，改完违反 begin <= end 会失败；`auto` 传布尔值切换自动/手动，不传不改动
- **注意**：`beginTime`/`endTime` 是业务时间窗口，允许修改（本表无创建/修改时间戳字段）
- **返回**：`data` 为更新后的完整 Activity 对象；id 不存在返回 `code: 1`

---

### 6. 删除活动

- **POST** `/api/admin/activity/{id}/delete`
- **路径参数**：`id` - 活动主键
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
5. `enable`/`auto` 是布尔值不是数字；时间字段是 ISO 字符串带 `T`。
6. 新增请求**不传** `activityCode` 即可拿到自动编码；传 `id`、改时间窗口均以后端校验结果为准。
7. `prizes` 只在活动列表接口对抽奖活动返回，其他接口（详情/按编码查/更新）**不带**该字段；活动与奖品的绑定/解绑走 PrizeApi.md 的「绑定活动」接口，本模块不提供修改入口。
