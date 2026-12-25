# 小程序 WebSocket 对接提示词

> 用途：整份发给前端智能体，作为实现小程序 WebSocket 长连接的完整依据。
> 后端：Spring Boot 单机版（当前业务规模约 30 人，token/会话均为内存实现）。

---

## 1. 你的任务

在小程序端实现与后端的 WebSocket 长连接模块（建议封装为 `utils/socket.js` 单例），要求：

1. 连接建立后能**接收服务端实时推送**（抽奖流程 + 问卷开题通知）；
2. **心跳保活**：每 25 秒发一次 PING；
3. **断线自动重连**：指数退避（2s 起、每次 ×2、上限 30s）；
4. **token 缓存与自愈**：token 优先复用，连续连接失败时自动重新登录换新 token；
5. 收到 `PROBLEM_START` 时提示用户并跳转答题页。

## 2. 连接信息

| 项 | 值 |
|---|---|
| 后端基地址（联调） | 走 nginx：`https://<域名>`（外部路径**不带**服务名前缀，nginx 转发时补）；直连后端调试：`http://localhost:6099/lotterySystem`（**必须带**服务名前缀，见 application.yaml 的 context-path） |
| WebSocket 端点 | 走 nginx：`wss://<域名>/ws?token=<token>`；直连后端：`ws://localhost:6099/lotterySystem/ws?token=<token>` |
| 端点路径 | **`/ws`**（注意不是 /ws/lottery；直连后端调试时前面要拼服务名 `/lotterySystem`） |
| 鉴权方式 | token 放 **URL query 参数**，后端握手拦截器校验，无效返回 HTTP 401（表现为 SocketTask `onError` → `onClose`） |
| 协议限制 | 开发者工具联调用 `ws://` 且勾选「不校验合法域名」；**真机正式环境必须 `wss://`**，且域名需在小程序管理后台「开发设置 → socket 合法域名」登记 |

## 3. token 获取与有效期

- 登录接口：`POST /api/wx/getOpenId`，body：`{ "code": "<wx.login() 返回的 code>" }`
- 返回结构：`{ "code": 0, "msg": "ok", "data": { "token": "...", "openid": "..." } }`
- **token 有效期 12 小时**，过期后握手 401
- **后端重启后内存中 token 全部失效**（token 是内存态），客户端必须能自愈：重连失败 → 重新 `wx.login()` → 重新登录 → 拿新 token 重连
- 判断约定：`code === 0` 视为成功，其余直接 toast `msg`

## 4. 消息协议

所有 WebSocket 消息均为 **JSON 文本帧**，统一信封：

```json
{ "type": "PROBLEM_START", "awardId": null, "data": { } }
```

| type | 方向 | 场景 | data 结构 |
|---|---|---|---|
| `PING` | 客户端 → 服务端 | 心跳 | 不传或 null |
| `PONG` | 服务端 → 客户端 | 心跳应答 | `{"ts": 毫秒时间戳}`，业务层忽略 |
| `DRAW_START` | 服务端 → 客户端 | 广播：开启一轮抽奖 | `{"awardId": 1, "roundNo": 2, "onlineCount": 28}` |
| `ASSIGN` | 服务端 → 客户端 | 定向推送：号码分配 | `"007"`（自己分到的号码字符串） |
| `DRAW_RESULT` | 服务端 → 客户端 | 广播：中奖结果 | `{"number": "007", "openid": "...", "roundNo": 2}`，据此高亮 |
| `PROBLEM_START` | 服务端 → 客户端 | 广播：问卷开题 | `{"activityCode": "...", "problemCode": "...", "problemName": "题干", "problemNo": 1, "problemNum": 4}` |
| `PROBLEM_RESULT` | 服务端 → 客户端 | 定向推送：个人得票（题目关闭统计后，按人逐个推送，各自数据不同） | `{"problemCode": "...", "peopleCode": "...", "rankCount": 3, "resultCount": "2||1||0", "votes": [2, 1, 0]}` |
| `PRIZE_ASSIGN` | 服务端 → 客户端 | 定向推送：奖项票号分配（管理端"构建抽奖人数"后逐人推送，各自数据不同） | `{"activityCode": "...", "prizeCode": "...", "prizeName": "一等奖", "numbers": ["12", "5", "33"]}` |
| `PRIZE_WIN` | 服务端 → 客户端 | 定向推送：开奖结果（仅中奖员工本人收到；一次开奖开出 N 人时开奖结束后统一推送 N 条，字段不变） | `{"activityCode": "...", "prizeCode": "...", "prizeName": "一等奖", "number": "33", "peopleCode": "EMP001"}` |
| `PRIZE_NOT_WIN` | 服务端 → 客户端 | 定向推送：开奖未中奖提示（本轮参与但未中奖的员工本人收到；与 `PRIZE_WIN` 同批发送，中奖者不会重复收到本条；历史轮已中奖者不参与本轮、不推） | `{"activityCode": "...", "prizeCode": "...", "prizeName": "一等奖"}`（无 number/peopleCode，未中奖没有号码） |

`awardId` 仅旧抽奖流程（DRAW_START/ASSIGN/DRAW_RESULT）有值，`PROBLEM_START`/`PROBLEM_RESULT`/`PRIZE_ASSIGN`/`PRIZE_WIN`/`PRIZE_NOT_WIN` 里恒为 `null`，忽略即可。

## 5. 必须实现的行为

1. **用 SocketTask**（`wx.connectSocket` 返回实例）管理连接，不要用全局 `wx.onSocketMessage`；
2. **心跳**：`onOpen` 后每 25 秒发送一次 `{"type":"PING"}`（小于网关常见 60s 空闲断链阈值）；收到 `PONG` 不进业务层；
3. **重连**：`onClose` 后指数退避重连；`onError` 后一般紧跟 `onClose`，重连统一挂在 `onClose` 上，避免重复触发；
4. **token 自愈**：token 缓存优先；**连续 2 次**连接失败视为 token 失效（后端重启/过期），清缓存强制重新登录再连；
5. **订阅退订**：页面 `onLoad` 订阅、`onUnload` 退订，防止重复回调与内存泄漏；
6. **跳转**：收到 `PROBLEM_START` → toast `problemName` → `wx.navigateTo` 携带 `activityCode` + `problemCode` 进答题页；
7. **去重**：服务端会在连接建立（含断线重连）后自动补发"当前题"的 `PROBLEM_START`，客户端按 `problemCode` 去重——已展示或已作答的题不再重复提示。
8. **票号覆盖**：同一奖品重复"构建抽奖人数"会推送新的 `PRIZE_ASSIGN`（票号全变），客户端**以最后一次为准做覆盖展示，不要累加**历史票号（服务端同连接推送有序，按到达顺序覆盖即可）；`/my` 查询返回的始终是最新分配。

## 6. 补发与掉线补偿

服务端会记住最近一次推送的题目（"当前题"）：

- **连接建立自动补发**：用户在推送之后才连上（晚进小程序/断线重连），握手成功后会立刻收到一次同样的 `PROBLEM_START`，无需人工干预；
- **客户端去重**：重连会触发补发，按 `problemCode` 去重，避免重复打扰；
- **REST 兜底**：答题页 `onLoad` 时仍可主动调 `POST /api/admin/unActivityProblem/activity/{activityCode}` 拉题（按 `problemNo` 升序，空数组不算错误），与补发形成双保险；
- 后端关闭问卷（`close/{活动编码}`）后不再补发。
- **票号推送不做补发**：`PRIZE_ASSIGN` 只在管理端"构建抽奖人数"时推一次，晚进/掉线的用户通过 REST 兜底 `POST /api/admin/unPrizePeople/my`（body `{ "openid": "..." }`）拉自己的票号，详见《UnPrizePeopleApi.md》。
- **开奖结果推送不做补发**：`PRIZE_WIN` / `PRIZE_NOT_WIN` 只在开奖结束时各推一次，晚进/掉线用户以 REST 兜底为准——进行中查 `/my`、已定局查 `/my/history`（见《UnPrizePeopleApi.md》），与推送数据一致。

全部管理端接口约定见《UnActivityProblemApi.md》，均为 POST。

## 7. 参考实现

### utils/socket.js（单例封装，可直接采用）

```js
// utils/socket.js —— WS 单例封装：心跳 + 指数退避重连 + token 缓存与自愈
let task = null
let heartbeatTimer = null
let reconnectTimer = null
let reconnectDelay = 2000
let manualClosed = false
let failCount = 0
let cachedToken = null
let options = {}                     // { url, login }  login: () => Promise<token>

const listeners = []                 // [{type, cb}]

function connect() {
  getToken().then(token => {
    manualClosed = false
    task = wx.connectSocket({ url: `${options.url}?token=${token}` })

    task.onOpen(() => { reconnectDelay = 2000; failCount = 0; startHeartbeat() })

    task.onMessage((res) => {
      let msg
      try { msg = JSON.parse(res.data) } catch (e) { return }
      if (msg.type === 'PONG') return              // 心跳应答不进业务
      listeners.forEach(l => l.type === msg.type && l.cb(msg.data, msg))
    })

    task.onClose(() => { stopHeartbeat(); autoReconnect() })
    task.onError(stopHeartbeat)                    // onError 后一般紧跟 onClose，重连统一交给它
  })
}

/** token 缓存优先；连续 2 次连接失败视为 token 失效，清缓存强制重新登录 */
function getToken() {
  if (cachedToken) return Promise.resolve(cachedToken)
  return options.login().then(t => { cachedToken = t; return t })
}

function startHeartbeat() {
  stopHeartbeat()
  heartbeatTimer = setInterval(() => {
    task && task.send({ data: JSON.stringify({ type: 'PING' }) })
  }, 25000)
}

function stopHeartbeat() {
  if (heartbeatTimer) { clearInterval(heartbeatTimer); heartbeatTimer = null }
}

function autoReconnect() {
  if (manualClosed || reconnectTimer) return
  failCount++
  if (failCount >= 2) cachedToken = null           // 连不上大概率 token 失效（后端重启/过期），换新
  reconnectTimer = setTimeout(() => {
    reconnectTimer = null
    reconnectDelay = Math.min(reconnectDelay * 2, 30000)
    connect()
  }, reconnectDelay)
}

function init(opt) { options = opt; connect() }

/** 订阅消息类型，返回退订函数（页面 onUnload 时调用） */
function on(type, cb) {
  const l = { type, cb }
  listeners.push(l)
  return () => { const i = listeners.indexOf(l); if (i > -1) listeners.splice(i, 1) }
}

function close() {
  manualClosed = true
  stopHeartbeat()
  if (reconnectTimer) { clearTimeout(reconnectTimer); reconnectTimer = null }
  task && task.close({})
  task = null
}

module.exports = { init, on, close }
```

### 页面接入示例

```js
const socket = require('../../utils/socket')

Page({
  onLoad() {
    // 订阅问卷开题广播
    this.unsub = socket.on('PROBLEM_START', (data) => {
      wx.showToast({ title: `请填写：${data.problemName}`, icon: 'none' })
      wx.navigateTo({
        url: `/pages/survey/index?activityCode=${data.activityCode}&problemCode=${data.problemCode}`
      })
    })

    // 订阅个人得票推送（题目关闭统计后服务端按 openId 逐人定向推送，无需主动查询）
    this.unsubResult = socket.on('PROBLEM_RESULT', (data) => {
      // data = {problemCode, peopleCode, rankCount, resultCount, votes}
      wx.showToast({ title: `你的得票 ${data.resultCount}`, icon: 'none' })
      wx.navigateTo({ url: `/pages/survey/result?problemCode=${data.problemCode}` })
    })

    // 订阅奖项票号分配（管理端"构建抽奖人数"后服务端逐人定向推送，无需主动查询）
    this.unsubAssign = socket.on('PRIZE_ASSIGN', (data) => {
      // data = {activityCode, prizeCode, prizeName, numbers}
      wx.showToast({ title: `${data.prizeName}：分到 ${data.numbers.length} 个票号`, icon: 'none' })
    })

    // 订阅开奖结果（只有中奖员工本人会收到）
    this.unsubWin = socket.on('PRIZE_WIN', (data) => {
      // data = {activityCode, prizeCode, prizeName, number, peopleCode}
      wx.showToast({ title: `恭喜中奖！${data.prizeName} 中奖票号 ${data.number}`, icon: 'none' })
    })

    // 订阅开奖未中奖提示（本轮参与但未中奖的员工本人会收到；与 PRIZE_WIN 二选一，不会都收到）
    this.unsubLose = socket.on('PRIZE_NOT_WIN', (data) => {
      // data = {activityCode, prizeCode, prizeName}，无 number 字段
      wx.showToast({ title: `很遗憾，${data.prizeName}未中奖`, icon: 'none' })
    })

    socket.init({
      url: 'ws://localhost:6099/lotterySystem/ws',   // 直连后端调试须带服务名前缀；正式环境走 nginx 为 wss://<域名>/ws 并配置合法域名
      login: () => this.doLogin()      // 返回 Promise<token>
    })
  },

  onUnload() {
    this.unsub && this.unsub()
    this.unsubResult && this.unsubResult()
    this.unsubAssign && this.unsubAssign()
    this.unsubWin && this.unsubWin()
    this.unsubLose && this.unsubLose()
  },

  doLogin() {
    return new Promise((resolve, reject) => {
      wx.login({
        success: ({ code }) => {
          wx.request({
            url: 'http://localhost:6099/lotterySystem/api/wx/getOpenId',   // 直连后端调试带 /lotterySystem 前缀；正式环境走 nginx 为 https://<域名>/api/wx/getOpenId
            method: 'POST',
            data: { code },
            success: (res) => res.data.code === 0
              ? resolve(res.data.data.token)
              : reject(res.data.msg)
          })
        }
      })
    })
  }
})
```

## 8. 验收清单

- [ ] 连接 `ws://.../ws?token=xxx` 能握手成功（token 无效时握手 401，不弹业务错误）
- [ ] 每 25s 一次 PING，长连接经网关代理不再被空闲断开
- [ ] 手动杀掉后端进程 → 客户端自动重连 → 后端重启完成 → 自愈成功（重新登录换新 token）
- [ ] 管理端调 `POST /api/admin/unActivityProblem/push/problem`（body 只需 `problemCode`）后，在线用户收到 `PROBLEM_START` 并跳答题页
- [ ] 管理端禁用题目（`enable=false`）后，在线用户自动收到各自的 `PROBLEM_RESULT` 个人得票推送，无需主动请求
- [ ] 掉线期间错过推送的用户，进答题页时能通过 REST 拉到题目
- [ ] 推送后才连接（模拟晚登录用户）能自动收到当前题 `PROBLEM_START` 补发；重连时已答过的题不重复提示（去重生效）
- [ ] 后端关闭问卷后，新连接用户不再收到补发
- [ ] 管理端调「构建抽奖人数」后，在线用户收到各自 `PRIZE_ASSIGN`，numbers 数量与自身票数一致、全局票号无重复
- [ ] 掉线/晚进用户可通过 `POST /api/admin/unPrizePeople/my` 拉到与推送一致的票号
- [ ] 管理端调「开奖」（约 3 秒×份数返回）后，每位中奖员工本人收到一条 `PRIZE_WIN`，number 与接口返回 `winners` 里自己的中奖票号一致
- [ ] 开奖后，本轮参与但未中奖且在线的员工本人收到一条 `PRIZE_NOT_WIN`（data 无 number 字段）；中奖员工不会同时收到未中奖推送；历史轮已中奖者（不在本轮参与列表）不会收到未中奖推送
- [ ] 页面反复进出不产生重复回调（订阅已退订）
