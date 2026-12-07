# lottery-system 实时抽奖系统（骨架版）

微信小程序参与 + Web 管理端发起的实时抽奖后端。**简易、快捷、可运行**——先跑通骨架再迭代。

- Java 8 + Spring Boot 2.7.18
- 原生 Spring WebSocket（非 STOMP，无额外中间件）
- H2 内存库（JPA），换 MySQL 只改配置
- 单机内存态（ConcurrentHashMap），多实例扇出留作升级项

## 启动

```bash
mvn spring-boot:run
# 或打包：mvn package && java -jar target/lottery-system-0.1.0-SNAPSHOT.jar
```

端口 8080。H2 控制台未开启（按需在 yaml 加 `spring.h2.console.enabled=true`）。

## 接口列表

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/login` | 登录签发 token。body: `{"code":"any","mockOpenid":"user_a"}`，开发期 mockOpenid 可固定身份 |
| POST | `/api/admin/award` | 创建奖项。body: `{"name":"一等奖","description":"iPhone"}` |
| GET | `/api/admin/award` | 奖项列表 |
| DELETE | `/api/admin/award/{id}` | 删除奖项 |
| POST | `/api/admin/award/{id}/round/start` | 开启本轮：给在线用户分配号码并推送 ASSIGN |
| GET | `/api/admin/award/{id}/round` | 查看当前轮分配结果 |
| POST | `/api/admin/award/{id}/draw` | 抽奖：随机抽号并广播 DRAW_RESULT |
| GET | `/api/admin/online` | 当前在线人数 |
| WS | `/ws/lottery?token={token}` | 小程序长连接（握手校验 token，失败返回 HTTP 401） |

## WebSocket 消息协议

统一 JSON：`{"type": "...", "awardId": 1, "data": ...}`

### 上行（客户端 → 服务端）

```json
{"type": "PING", "awardId": null, "data": null}
```
建议每 30s 一次，服务端回 PONG；断线后小程序需重连（重连携带原 token）。

### 下行（服务端 → 客户端）

```json
// PONG 心跳应答
{"type":"PONG","awardId":null,"data":{"ts":1733500000000}}

// DRAW_START 开启一轮（广播）
{"type":"DRAW_START","awardId":1,"data":{"roundNo":1,"onlineCount":3}}

// ASSIGN 定向推送自己的号码（每人只收到自己的）
{"type":"ASSIGN","awardId":1,"data":"007"}

// DRAW_RESULT 中奖（广播，前端据此高亮 data.number）
{"type":"DRAW_RESULT","awardId":1,"data":{"roundNo":1,"number":"007","openid":"user_a","remaining":2}}
```

## 前端对接注意事项

1. **顺序**：先 `/api/login` 拿 token → 再连 WS → 收到 `DRAW_START` 等待 → 收到 `ASSIGN` 展示我的号码 → 收到 `DRAW_RESULT` 判断 `data.number` 是否等于自己的号码，是则高亮。
2. **高亮判断**：小程序端保存 ASSIGN 推来的号码，DRAW_RESULT 时做字符串比对即可，不要依赖 openid（管理端 data 里带 openid 仅供调试）。
3. **号码分配以连接时刻为准**：开启本轮后才连上的用户不参与本轮，需等下一轮。重连用户若在本轮开启前已在线会重新分配（内存态，重启后全员需重新登录+重连）。
4. **同轮多次抽奖**：抽中的号码即出池，管理端可对同一奖项连续 draw（一等奖→二等奖）。号码抽完奖项自动置 FINISHED。
5. **管理端跨域**：`/api/**` 已放开 CORS，生产请收紧 `WebConfig`。

## 扩展点（代码内均有 TODO/占位标注）

| 位置 | 占位内容 | 升级方向 |
|---|---|---|
| `LoginController` | mock openid | 真实 code2session（配置 appid/secret） |
| `TokenService` | UUID token + 内存表 | 换 JWT 无状态化 |
| `AwardService.roundStates` | 轮次/分配纯内存 | 落表 t_draw_round（JPA 已就绪） |
| `WebSocketSessionRegistry` | 单机 session map | Redis pub/sub 多实例扇出 |
| `DrawController` | 管理端无鉴权 | Spring Security / 网关校验 |
| `DrawService` | 无防作弊审计 | 抽奖日志落库、号码池校验 |

## 测试命令（登录 → 连接 → 分配 → 抽奖 → 广播）

以下链路已实测通过（两个 WS 用户在线，分配 001/002，抽中 001 定向+广播均正确）：

```bash
# 1. 模拟登录拿 token（mockOpenid 固定身份，多用户换不同值）
curl -X POST http://localhost:8080/api/login -H "Content-Type: application/json" -d '{"mockOpenid":"user_a"}'

# 2. 用上一步的 token 建 WS 连接（另开两个终端可模拟多用户）
wscat -c "ws://localhost:8080/ws/lottery?token=<TOKEN1>"
# 连上后发心跳：{"type":"PING"}

# 3. 创建奖项 → 开启本轮（WS 端收到 DRAW_START + 各自 ASSIGN）→ 抽奖（WS 端收到 DRAW_RESULT）
curl -X POST http://localhost:8080/api/admin/award -H "Content-Type: application/json" -d '{"name":"First Prize"}'
curl -X POST http://localhost:8080/api/admin/award/1/round/start
curl -X POST http://localhost:8080/api/admin/award/1/draw
```

> ⚠️ Windows Git Bash 下 curl 直接发中文 JSON 会被本地编码（GBK）弄坏导致 400，
> 测试时请求体先用英文，或改用 `--data-binary` + UTF-8 文件；真实前端发标准 UTF-8 不受影响。
