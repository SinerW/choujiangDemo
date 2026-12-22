# 抽奖因子管理 REST API 文档

> 模块：抽奖系统 - 奖项抽奖因子配置（prize_factor 表）
> 基础路径：`/api/admin/prizeFactor`
> 请求方式：**全部为 POST**（安全约定：参数不进 URL、PUT/DELETE 不经过网关拦截；动作靠路径后缀区分）
> 鉴权：管理端暂不校验（内网/开发期假定可信）
> 与奖品的关系：`prize.factor = true` 的奖品才走因子抽奖，因子明细（名称/类型/占比梯度）配置在本表，通过 `prizeCode` 关联奖品

---

## 统一响应结构

所有接口返回统一 JSON 结构 `ApiResult<T>`：

```json
{
  "code": 0,      // 0 = 成功，1 = 失败（业务校验不通过）
  "msg": "ok",    // 失败时为具体错误信息（中文）
  "data": ...     // 成功时的数据；失败时为 null
}
```

前端判断约定：**`code === 0` 视为成功**，其余情况直接展示 `msg`。

---

## 数据模型：PrizeFactor

| 字段 | 类型 | 说明 |
|---|---|---|
| `id` | number | 主键 |
| `factorCode` | string | 因子编码（**新增不传时后端自动生成**，前缀 `PZF`；传了会和别的因子查重） |
| `prizeCode` | string | 奖品编码（**新增必填**，关联 prize.PrizeCode 且奖品必须已存在；**关联键不支持更新换绑**，换绑走删除+重新创建） |
| `factorName` | string | 因子名称（**新增必填**） |
| `factorType` | number | 因子类型：`0` 时间类型 / `1` 数字类型（可空，传了必须是 0 或 1） |
| `enable` | boolean | 是否启用：`true` 启用 / `false` 禁用（**新增不传默认 `true`**） |
| `factorBusiness` | string | 因子业务（可空）：`"START"`=入职时间 / `"All"`=总票数 / `"PEOPLE"`=个人得票数，决定人数构建（buildPrizeNumber）时取哪类数据 |
| `formActivityCode` | string | 因子来源活动编码（可空）：`factorBusiness` 取投票类数据（All/PEOPLE）时关联的问卷活动编码 |
| `factorContent` | string | 因子占比：使用 `||` 分割、按梯度排列（如 `"30||40||30"`；可空；段语义随因子类型而定，后端暂只校验每段非空） |

### 字段说明

- **本表没有时间字段**（DDL 无 AddTime/UpdateTime 列），返回数据里不存在 `addTime`/`updateTime`
- 列名 `FoctorContent` 是建表时的拼写笔误，**仅存在于数据库层**；接口字段名统一是 `factorContent`，前端无感知（`FormActivityCode` 的 Form 同理，接口字段名是 `formActivityCode`）
- `factorBusiness` / `formActivityCode` 后端仅做透传存储，不校验取值；消费语义在人数构建逻辑（`buildPrizeNumber`）中落地：`All`/`PEOPLE` 依赖 `formActivityCode` 关联的问卷投票数据，`START` 取入职时间
- 同一奖品可配多条因子，不做名称防重

---

## 接口列表

### 1. 新增抽奖因子

- **POST** `/api/admin/prizeFactor`
- **Body**：`application/json`

```json
{
  "prizeCode": "PZ20261211143025K7M3",
  "factorName": "晚间时段权重",
  "factorType": 1,
  "factorContent": "30||40||30",
  "enable": true
}
```

- **校验规则**（不通过返回 `code: 1`）：
  - `prizeCode` 必填且奖品必须真实存在
  - `factorName` 必填
  - `factorType` 传了必须是 0 或 1
  - `factorContent` 传了则 `||` 分割后每段不能为空
  - `factorCode` 传了会和已有因子查重
- **返回**：`data` 为新增成功后的完整对象（含 id、生成的编码）

---

### 2. 因子列表

- **POST** `/api/admin/prizeFactor/list`
- **Query 参数**（enable 在 URL 上，不在 body 里）：

| 参数 | 必填 | 说明 |
|---|---|---|
| `enable` | 否 | `true`=只查启用的，`false`=只查禁用的；不传查全部 |

- **返回**：`data` 为 PrizeFactor 数组（按 id 倒序，新配置在前）

---

### 3. 按奖品查因子列表（奖项配置因子页用）

- **POST** `/api/admin/prizeFactor/prize/{code}`
- **路径参数**：`code` - 奖品编码（如 `PZ20261211143025K7M3`）
- **返回**：`data` 为该奖品的因子数组（按 id 升序）；未配置因子时返回**空数组**，不算错误

---

### 4. 按因子编码查询

- **POST** `/api/admin/prizeFactor/code/{code}`
- **路径参数**：`code` - 因子编码（如 `PZF20261220150000K7M3`）
- **返回**：`data` 为单个对象；不存在返回 `code: 1`

---

### 5. 因子详情

- **POST** `/api/admin/prizeFactor/{id}`
- **路径参数**：`id` - 因子主键
- **返回**：`data` 为单个对象；id 不存在返回 `code: 1`

---

### 6. 更新因子

- **POST** `/api/admin/prizeFactor/{id}/update`
- **Body**：`application/json`（**部分更新**：只传需要改的字段，未传的字段不会被覆盖）

```json
{
  "factorName": "晚间时段权重（调整）",
  "factorContent": "20||50||30",
  "enable": true
}
```

- **校验规则**：`factorType` 传了必须是 0 或 1；`factorContent` 传了每段不能为空；`factorCode` 传了会和别的因子查重
- **注意**：`prizeCode`（关联键）不支持更新换绑，传了会被忽略；换绑走"删除 + 重新创建"
- **返回**：`data` 为更新后的完整对象；id 不存在返回 `code: 1`

---

### 7. 删除因子

- **POST** `/api/admin/prizeFactor/{id}/delete`
- **路径参数**：`id` - 因子主键
- **返回**：`data` 为 `null`，`code: 0` 即删除成功；id 不存在返回 `code: 1`

---

## 接入注意事项

1. **所有请求都是 POST**，不要用 PUT/DELETE。
2. 列表接口的 `enable` 是 **URL query 参数**，其余写操作是 JSON body。
3. 按奖品查因子接口查不到时返回**空数组 `[]`** 且 `code: 0`，不算错误。
4. `enable` 是布尔值不是数字；`factorType` 是数字 0/1 不是字符串。
5. 错误处理统一按 `code !== 0` 处理，`msg` 可直接 toast 给用户。
6. 因子的消费入口是「构建抽奖人数」接口（`PrizeController` 的 `buildPrizeNumber`）：按 `factorBusiness`（START/All/PEOPLE）取数、按 `factorContent` 梯度加票；前端配置时 `factorBusiness` 三选一，占比梯度含义勿在前端硬编码。
