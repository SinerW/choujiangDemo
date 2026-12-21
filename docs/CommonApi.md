# 微信基础接口 REST API 文档

> 模块：抽奖系统 - 微信基础能力（CommonController：登录换 openid、生成小程序码）
> 基础路径：`/api`
> 请求方式：**全部为 POST**（与 admin 模块约定一致：参数不进 URL）
> 鉴权：本模块不校验 token（登录本身就是发 token 的入口）；登录返回的 token 用于 WebSocket 握手及后续业务接口

---

## 统一响应结构

所有接口返回统一 JSON 结构 `ApiResult<T>`：

```json
{
  "code": 0,      // 0 = 成功，1 = 失败（业务校验不通过 / 微信侧报错）
  "msg": "ok",    // 失败时为具体错误信息（中文，含微信原始 errmsg）
  "data": ...     // 成功时的数据；失败时为 null
}
```

前端判断约定：**`code === 0` 视为成功**，其余情况直接展示 `msg`。

---

## 接口列表

### 1. 小程序登录（code 换 openid / token）

- **POST** `/api/wx/getOpenId`
- **Body**：`application/json`

```json
{
  "code": "0a3Xk9000Qw1zT01Vw400..."
}
```

- **说明**：`code` 由小程序端 `wx.login()` 获取，**一次性、5 分钟过期**；后端拿它请求微信 jscode2session 换 openid，再用 openid 签发本系统 token。
- **校验规则**（不通过返回 `code: 1`）：
  - `code` 必填
  - 微信侧失败（code 已使用/过期等）：msg 为 `微信登录失败: {errmsg}`
- **返回**：`data` 为 token 和 openid

```json
{
  "code": 0,
  "msg": "ok",
  "data": { "token": "e3b0c44298fc1c14...", "openid": "oXyz1234567890" }
}
```

- **用途**：`token` 用于 WebSocket 握手（`/ws/lottery?token=xxx`）和后续接口；`openid` 是用户在本系统的唯一标识（人员绑定等业务用它）。

---

### 2. 获取雪花 ID

- **POST** `/api/getSnowId`
- **参数**：无（Body 可为空）
- **说明**：返回纯数字雪花（18~19 位字符串）。前端生成小程序码前先调它，把返回值原样当 `scene` 传给 `/api/build/qrCode`——纯数字天然满足微信 scene 的字符集要求，扫码进入后凭它反查业务数据。
- **注意**：`data` 是**字符串**，前端全程按字符串使用，不要用 `Number()`/`parseInt` 转数字——雪花超出 JS 安全整数范围（2^53），转数字会丢精度变成错的值。

```json
{
  "code": 0,
  "msg": "ok",
  "data": "184693524836864000"
}
```

- **失败**：系统时间回拨等极端情况返回 `code: 1`，msg 为 `雪花ID生成失败: ...`

---

### 3. 生成小程序码

- **POST** `/api/build/qrCode`
- **Body**：`application/json`
- **参数是任意 map**：后端**整体透传**微信 `getwxacodeunlimit` 接口，不设固定字段——微信支持的参数（含以后新增的）前端直接传即可，不用等后端改代码。

常用字段（除 `scene` 微信必填外，其余不传走微信默认值）：

| 字段 | 类型 | 说明 |
|---|---|---|
| `scene` | string | **微信必填**。码里携带的业务参数，最长 32 个可见字符；推荐传雪花 ID（先调接口 2 获取），扫码后凭它反查业务 |
| `page` | string | 扫码落地页路径，如 `pages/index/index`；不传默认主页。必须是该版本小程序里存在的页面，否则报错 |
| `env_version` | string | 要打开的小程序版本：`release` 正式版（默认）/ `trial` 体验版 / `develop` 开发版 |
| `check_path` | boolean | 是否校验 `page` 存在，`false` 跳过校验（page 还没发布时临时用） |
| `width` | number | 码的宽度，px，范围 280~1280，默认 430 |
| `auto_color` | boolean | 自动配置线条颜色 |
| `line_color` | object | 线条颜色 `{"r":0,"g":0,"b":0}`，`auto_color` 为 `false` 时生效 |
| `is_hyaline` | boolean | 是否透明底 |

请求示例：

```json
{
  "scene": "184693524836864000",
  "page": "pages/index/index",
  "env_version": "trial",
  "width": 430
}
```

- **返回**：`data` 为图片内容（后端拿到微信返回的 PNG 二进制，JSON 序列化后是 **base64 字符串**）：

```json
{
  "code": 0,
  "msg": "ok",
  "data": "iVBORw0KGgoAAAANSUhEUgAA..."
}
```

前端展示（拼 data URL 直接给 image 组件）：

```js
this.setData({ qrUrl: 'data:image/png;base64,' + res.data })
// <image src="{{qrUrl}}" />
```

- **失败场景**（均为 `code: 1`）：
  - 微信业务校验不过（scene 缺失/超长、page 不存在、版本不对等）：msg 为 `小程序码生成失败: {微信 errmsg}`，可直接展示定位问题
  - access_token 获取失败：msg 为 `小程序码生成失败`
  - 请求微信网络异常：msg 为 `小程序码生成失败，请稍后重试`

---

## 接入注意事项

1. **登录先行**：`/api/wx/getOpenId` 是一切的前提，token 拿到后才能连 WebSocket、调业务接口。
2. **access_token 后端已缓存约 1 小时**（官方有效期 2 小时，提前失效留余量），前端无需关心，也不要自己直连微信接口。
3. **联调必传 `env_version: "trial"`**：页面还没发正式版时，默认 `release` 会报 page 不存在；正式发布后可去掉该字段。
4. **scene 推荐用雪花**：生成码前先调 `/api/getSnowId`，返回值原样传给 scene；扫码进入后在页面 `options.scene` / `wx.getLaunchOptionsSync()` 里拿回雪花，再用它调后端反查业务数据。纯数字天然满足微信字符集要求（scene 不支持中文）。
5. scene 最长 32 个可见字符（`&` `=` `?` 都算），超长微信直接报错，后端会把微信 errmsg 原样带回。
6. 小程序码生成次数无上限，但同一参数反复生成浪费调用，前端可按请求参数做本地缓存（base64 存本地即可复用展示）。
7. 雪花接口返回的 `data` 是字符串，前端全程按字符串使用（存 storage、传参都保持字符串），不要 `Number()` 转数字，会丢精度。
8. 错误处理统一按 `code !== 0` 处理，`msg` 可直接 toast 给用户。
