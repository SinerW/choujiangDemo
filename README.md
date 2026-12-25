# lottery-system 公司活动后端（签到 · 问卷 · 抽奖）

微信小程序参与 + Web 管理端发起的公司活动后端：活动管理、人员签到、问卷答题与得票统计、按因子加权的票号抽奖（多轮一次抽完）、WebSocket 实时推送、小程序码生成。

- Java 8 + Spring Boot 2.7.18（Lombok 1.18.38）
- 原生 Spring WebSocket（非 STOMP，无额外中间件）
- MySQL 8 + MyBatis（接口 + XML 写法）+ Druid 连接池
- 微信能力（登录/小程序码）对齐公司项目 wendang-mini 的实现方式：URL 模板配置 + MiniConfig + HttpClientService
- 单机内存态（登录 token、WS 会话）：多实例部署时 token 换 Redis、扇出换 pub/sub，签发/校验逻辑不变

## 业务链路（一场活动的时序）

```
创建活动 → 绑定人员/签到（签到码+小程序码） → 问卷答题（WS 广播开题，关闭统计后逐人推得票）
        → 配置奖品与因子（入职时间/总票数/个人得票加权） → 构建抽奖人数（算票数、随机发票号、PRIZE_ASSIGN 逐人推送）
        → 开奖（一次调用抽完全部份数，PRIZE_WIN 每轮定向推送中奖者，中奖者跨活动禁用）
        → 小程序进页主动查询兜底（WS 推送为主，查询为辅）
```

## 快速启动

```bash
mvn spring-boot:run          # 本地跑（默认 local 环境）
mvn package                  # 打本地包：jar 内置 local 数据源
mvn package -Pprod           # 打线上包：jar 内置 prod 数据源，上传后 java -jar 零参数启动
```

- 端口 **6099**，context-path **/lotterySystem**（见下文「路径与服务名」）
- 主类 `com.example.lottery.LotteryApplication`
- 环境：`application-local.yaml`（本地库）/ `application-prod.yaml`（公司线上库），打包时由 Maven profile 选定；应急可用 `--spring.profiles.active=local/prod` 运行时覆盖（无需重打包）

### 数据库注意（踩过的坑）

- `lottery` 库默认字符集是 latin1，**建表必须显式 `utf8mb4`**，否则中文插入报 1366——先查库/表字符集再排错
- DDL 在 `sql/` 目录（表清单见下文）

## 路径与服务名（context-path + nginx）

| 场景 | 地址 | 前缀 |
|---|---|---|
| 外部（小程序/管理端，走 nginx） | `https://<域名>/api/...`、`wss://<域名>/ws` | **不带**服务名，nginx 转发时补 |
| 直连后端调试（postman/本地联调） | `http://localhost:6099/lotterySystem/api/...`、`ws://localhost:6099/lotterySystem/ws` | **必须带** `/lotterySystem` |

nginx 映射（WS 转发必须带 Upgrade 三件套）：

```nginx
location /api {
    proxy_pass http://127.0.0.1:6099/lotterySystem/api;
    proxy_set_header Host $host;
    proxy_set_header X-Real-IP $remote_addr;
}
location /ws {
    proxy_pass http://127.0.0.1:6099/lotterySystem/ws;
    proxy_http_version 1.1;
    proxy_set_header Upgrade $http_upgrade;
    proxy_set_header Connection "upgrade";
    proxy_read_timeout 3600s;
}
```

注意：Spring 加了 context-path、nginx 还是旧配置的窗口期内外部请求会 404，两边上线要一起切（挑活动空档）。

## 配置说明（application.yaml）

| 配置 | 用途 |
|---|---|
| `mini.appid` / `mini.appSecret` | 小程序凭证，经 `MiniConfig` 注入（与 wendang-mini 一致） |
| `wx.openId` | jscode2session URL 模板（占位符 APPID/SECRET/JSCODE），登录换 openid |
| `wx.stableToken` | **stable_token 稳定版接口**（POST JSON），有效期内重复调用返回同一个 token，解决旧 `/cgi-bin/token` 多端互踩 40001 问题 |
| `wx.unlimited` | getwxacodeunlimit URL 模板（占位符 ACCESSTOKEN），生成小程序码 |
| `lottery.max-number` | 骨架期旧抽奖流程（AwardService）的号码上限 001~999，现行票号抽奖不使用 |

## 双 token 机制（别混淆）

| | 微信 access_token | 本系统登录 token |
|---|---|---|
| 给谁用 | 后端 → 微信服务器 | 小程序 → 本系统 |
| 获取 | `stable_token` 接口拉取（POST JSON） | `POST /api/wx/getOpenId`：wx.login code → jscode2session 换 openid → 签发 UUID |
| 实现 | `WxAccessTokenService`，内存缓存 **1 小时**（官方 2h 留余量），业务报 40001/42001 时强刷自愈 | `TokenService`，内存 Map，有效期 **12 小时**，惰性删除 + 每 10 分钟定时清扫，重复登录不互踢 |
| 校验方 | 无（只用） | WS 握手拦截器 `WsAuthInterceptor`（`?token=xxx`，无效 401） |

## 接口文档索引（详细参数/示例见 docs/）

| 文档 | 覆盖内容 |
|---|---|
| `docs/CommonApi.md` | 登录换 token、雪花 ID、小程序码生成（参数整体透传微信） |
| `docs/ActivityApi.md` | 活动增删改查 |
| `docs/PeopleApi.md` | 人员（员工）管理 |
| `docs/UnActivityPeopleApi.md` | 活动-人员关联与签到（签到码、扫码签到、查签到状态） |
| `docs/UnActivityProblemApi.md` | 问卷题目管理、开题推送、个人得票查询 |
| `docs/UnProblemPeopleApi.md` | 答题记录（按题/按人统计） |
| `docs/PrizeFactorApi.md` | 抽奖因子配置（START/All/PEOPLE） |
| `docs/PrizeApi.md` | 奖品管理、绑定活动、构建抽奖人数、**开奖（第 9 节，含一次抽完规则）** |
| `docs/UnPrizePeopleApi.md` | 小程序侧票号查询（进行中/历史含中奖记录） |
| `docs/WebSocketPrompt.md` | WS 连接方式、消息协议、心跳重连、联调自查清单 |

核心接口速查：

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/wx/getOpenId` | 登录：code 换 token+openid |
| POST | `/api/getSnowId` | 纯数字雪花 ID（当小程序码 scene 用；返回是字符串，勿转数字，超 JS 安全整数） |
| POST | `/api/build/qrCode` | 生成小程序码（body 整体透传微信 getwxacodeunlimit；返回 base64 图片） |
| POST | `/api/admin/unActivityPeople/sign/qrcode` | 生成签到码 |
| POST | `/api/admin/unActivityProblem/push/problem` | 问卷开题（WS 广播 PROBLEM_START） |
| POST | `/api/admin/prize/build/prizeNumber` | 构建抽奖人数：算票数、随机发票号、PRIZE_ASSIGN 逐人推送 |
| POST | `/api/admin/prize/begin/prize` | 开奖：一次调用抽完全部份数（阻塞约 3 秒×份数，返回 `winners` 列表） |
| POST | `/api/admin/unPrizePeople/my` | 自己进行中的票号（WS 推送兜底） |
| POST | `/api/admin/unPrizePeople/my/history` | 自己的历史记录（含中奖与已开奖未中奖） |

## WebSocket 概览

- 端点：`/ws?token=<token>`（外部 `wss://<域名>/ws?token=<token>`），原生 WebSocket，握手时校验 token 并绑定 openid，后续按 openid 定向推送
- 心跳：客户端每 25 秒发 `{"type":"PING"}`，服务端回 PONG
- 消息类型（统一信封 `{"type": "...", "awardId": ..., "data": ...}`）：

| 类型 | 方向 | 用途 |
|---|---|---|
| `PING` / `PONG` | 双向 | 心跳 |
| `PROBLEM_START` | 广播 | 问卷开题，小程序跳答题页 |
| `PROBLEM_RESULT` | 定向 | 题目关闭统计后逐人推个人得票 |
| `PRIZE_ASSIGN` | 定向 | 票号分配：本人分到的票号数组 |
| `PRIZE_WIN` | 定向 | 开奖结果：仅中奖者本人收到，一条报文一个中奖者（字段 activityCode/prizeCode/prizeName/number/peopleCode） |
| `DRAW_START` / `ASSIGN` / `DRAW_RESULT` | 广播/定向 | 骨架期旧抽奖流程（award 维度，awardId 仅这三种有值） |

推送策略：**推送为主、查询兜底**——在线用户实时收 WS；掉线/晚进的用户进页时调 `my` / `my/history` / `result/my` 主动查询，两边数据一致。

## 数据库表

| 表 | 用途 |
|---|---|
| `t_activity` | 活动 |
| `t_people` | 人员（含 openid 绑定，WS 定向推送靠它桥接） |
| `t_un_activity_people` | 活动-人员关联与签到状态（中奖者跨活动禁用落在这） |
| `t_un_activity_problem` | 问卷题目 |
| `t_un_problem_people` | 答题记录 |
| `t_un_people_problem_result` | 题目得票结果（All/PEOPLE 因子的数据源） |
| `t_prize` | 奖品（PrizeNum 份数，开奖原子递减，归零自动禁用） |
| `t_prize_factor` | 抽奖因子 |
| `t_un_prize_people` | 票号分配与中奖回填（WinPrize/WinNumber/WinRound，一人一行） |
| `t_award` | 骨架期旧流程的奖项（现行链路不使用） |

## 关键机制备忘

- **开奖一次抽完**：一次调用把奖品份数逐轮抽完，中奖行即轮置 `enable=false` 整行退出号码池（中过的人名下全部票号不再参与）；每轮滚动 3 秒 → 占份 → 回填 → WS 推送 → 中奖者跨活动禁用；收尾批量标记未中奖。详见 PrizeApi.md 第 9 节
- **同奖品互斥**：构建票号与开奖共用 `busyPrizes` 互斥，冲突调用直接失败（`该奖品正在分配或开奖中`）
- **计票规则**：每人基础 20 票，按因子累加（入职时间分档 / 来源活动总榜 / 个人得票×系数），上限 40 票；号码 1~总票数洗牌后按人切牌，一人多号 `||` 拼接存储
- **已知边界**：管理端接口无鉴权（内网可信环境前提），`/api/**` CORS 全放开（开发期），生产如需收紧改 `WebConfig` / 加网关校验

## 本地自测

```bash
# 雪花 ID（无鉴权，最简连通性检查；注意直连要带 /lotterySystem 前缀）
curl -X POST http://localhost:6099/lotterySystem/api/getSnowId

# 登录（code 需真机/开发者工具 wx.login() 获取，无法 curl 直接模拟）
# 管理端接口（构建/开奖/推送等）无鉴权，可直接调，参数见 docs/ 对应文档
```

> 小程序端联调按 `docs/WebSocketPrompt.md` 的接入步骤与自查清单走。
