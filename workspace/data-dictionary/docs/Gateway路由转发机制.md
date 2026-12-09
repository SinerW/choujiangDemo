# Gateway 路由转发机制说明

## 核心概念

Gateway 作为统一入口，负责将前端请求转发到不同的业务系统。

## 当前系统配置

你的 `dictionary-gateway/application.yml` 已配置：

```yaml
spring:
  cloud:
    gateway:
      discovery:
        locator:
          enabled: true          # 关键配置：启用服务发现
          lower-case-service-id: true
```

## 转发方式

### 方式一：服务名自动转发（当前已启用）⭐

**工作原理：**

```
┌─────────────┐
│ Vue 前端    │
└──────┬──────┘
       │
       │ http://localhost:9090/sjzd-org-api/user/login
       ↓
┌──────────────────────────────────────┐
│         Gateway (9090)               │
│                                        │
│  1. 解析路径：/sjzd-org-api/xxx      │
│  2. 提取服务名：sjzd-org-api        │
│  3. 查询 Nacos 获取服务实例        │
│  4. 负载均衡转发                   │
└───────────────┬────────────────────┘
                │
                │ http://sjzd-org-api/user/login
                ↓
┌──────────────────────────────────────┐
│      sjzd-org-api (8080)            │
│      • 处理业务逻辑                  │
│      • 访问数据库                    │
└──────────────────────────────────────┘
```

**请求对照表：**

| 前端请求 | Gateway 转发到 | 说明 |
|----------|---------------|------|
| `/sjzd-org-api/user/login` | `sjzd-org-api/user/login` | 自动提取服务名 |
| `/sjzd-org-api/person/list` | `sjzd-org-api/person/list` | 无需配置规则 |
| `/sjzd-org-api/org/tree` | `sjzd-org-api/org/tree` | 自动服务发现 |

**新增微服务时：**
```
1. 创建新服务（如：data-dict-service）
2. 注册到 Nacos
3. 前端立即使用：/data-dict-service/xxx
4. ✅ 无需修改 Gateway 配置
```

---

### 方式二：自定义路由规则（可选配置）

如果你想使用自定义路径前缀：

```yaml
spring:
  cloud:
    gateway:
      discovery:
        locator:
          enabled: true
          lower-case-service-id: true
      routes:
        # 方案 A：直接转发到服务
        - id: user-route
          uri: lb://sjzd-org-api
          predicates:
            - Path=/api/user/**
          filters:
            - StripPrefix=2
        
        # 方案 B：按功能模块分类路由
        - id: person-route
          uri: lb://sjzd-org-api
          predicates:
            - Path=/api/person/**
          filters:
            - StripPrefix=2
```

**请求对照表：**

| 前端请求 | StripPrefix | Gateway 转发到 | 说明 |
|----------|-------------|---------------|------|
| `/api/user/list` | 去掉 `/api/user` | `/list` | 去掉前2级路径 |
| `/api/org/list` | 去掉 `/api/org` | `/list` | 去掉前2级路径 |
| `/sjzd-org-api/user/list` | 不处理 | `/sjzd-org-api/user/list` | 服务名方式 |

---

## Nacos 服务发现流程

```
Gateway 启动
    ↓
连接到 Nacos (127.0.0.1:8848)
    ↓
订阅服务列表事件
    ↓
sjzd-org-api 上线
    ↓
Nacos 推送服务实例信息
    ↓
Gateway 更新路由表
    ↓
前端请求 /sjzd-org-api/xxx
    ↓
Gateway 从内存路由表查找服务
    ↓
负载均衡转发
```

---

## 实际配置示例

### 当前系统完整流程

#### 1. 启动顺序
```bash
# ① 启动 Nacos
startup.cmd -m standalone

# ② 启动 sjzd-org-api (自动注册)
# → 注册为: sjzd-org-api
# → 实例地址: 192.168.x.x:8080

# ③ 启动 Gateway (自动发现)
# → 从 Nacos 拉取服务列表
# → 建立路由映射
```

#### 2. 前端请求
```javascript
// src/api/user.js
import request from '@/utils/request'

export function login(data) {
  // 请求：/sjzd-org-api/user/login
  return request({
    url: '/sjzd-org-api/user/login',
    method: 'post',
    data: { userCode: 'admin', password: '123456' }
  })
}
```

#### 3. Gateway 处理
```yaml
# 内部处理流程
请求到达: /sjzd-org-api/user/login
  ↓
解析服务名: sjzd-org-api
  ↓
查询 Nacos: 
  - 服务名: sjzd-org-api
  - 实例列表: [192.168.1.100:8080, 192.168.1.101:8080]
  ↓
负载均衡: 选择 192.168.1.100:8080
  ↓
转发请求: http://192.168.1.100:8080/user/login
```

---

## 路径处理说明

### 全路径转发（服务名方式）

```
前端：http://gateway:9090/sjzd-org-api/user/login
      ↓
Gateway：http://sjzd-org-api/user/login
      ↓
后端：接收为 /user/login
```

### 前缀剥离（自定义路由方式）

```
前端：http://gateway:9090/api/user/login
      ↓
Gateway：去掉 /api/user
      ↓
后端：http://sjzd-org-api/login
```

**StripPrefix 工作原理：**
- `StripPrefix=2`：去掉前 2 个路径段
- `/api/user/login` → 去掉 `/api/user` → `/login`

---

## 服务发现配置详解

### Gateway 配置项

```yaml
spring:
  cloud:
    gateway:
      discovery:
        locator:
          enabled: true              # 启用服务发现
          lower-case-service-id: true  # 服务名转小写
```

| 配置项 | 作用 | 默认值 |
|--------|------|--------|
| `enabled` | 是否启用服务发现 | false |
| `lower-case-service-id` | 服务名是否小写 | false |

**示例：**
```java
// Nacos 中注册的服务名
Nacos Service: SJZD-Org-API

// lower-case-service-id: false
前端请求: /SJZD-Org-API/user/login

// lower-case-service-id: true (推荐)
前端请求: /sjzd-org-api/user/login
```

---

## 添加新业务系统

### 场景：新增数据字典服务

#### 1. 创建新服务
```yaml
# data-dict-service/bootstrap.yml
spring:
  application:
    name: data-dict-service  # 新服务名
  cloud:
    nacos:
      discovery:
        server-addr: 127.0.0.1:8848
```

#### 2. 启动新服务
```bash
# 新服务启动后自动注册到 Nacos
# Gateway 自动发现新服务
```

#### 3. 前端立即使用
```javascript
// 无需修改 Gateway 配置！
export function getDictList() {
  return request({
    url: '/data-dict-service/dict/list',
    method: 'get'
  })
}
```

**完整链路：**
```
前端: /data-dict-service/dict/list
  ↓
Gateway: 
  - 识别服务名: data-dict-service
  - 从 Nacos 获取实例
  - 转发到: http://data-dict-service/dict/list
  ↓
data-dict-service: 处理请求
```

---

## 高级路由配置

### 按业务模块分类路由

```yaml
spring:
  cloud:
    gateway:
      routes:
        # 用户管理模块
        - id: user-module
          uri: lb://sjzd-org-api
          predicates:
            - Path=/api/sys/user/**
          filters:
            - StripPrefix=3
        
        # 人员管理模块
        - id: person-module
          uri: lb://sjzd-org-api
          predicates:
            - Path=/api/sys/person/**
          filters:
            - StripPrefix=3
        
        # 组织架构模块
        - id: org-module
          uri: lb://sjzd-org-api
          predicates:
            - Path=/api/sys/org/**
          filters:
            - StripPrefix=3
```

| 前端请求 | 去掉前缀 | 转发到 |
|----------|----------|--------|
| `/api/sys/user/list` | `/api/sys/user` | `/list` |
| `/api/sys/person/123` | `/api/sys/person` | `/123` |
| `/api/sys/org/tree` | `/api/sys/org` | `/tree` |

---

## 负载均衡策略

Gateway 默认使用 **轮询（Round Robin）** 负载均衡：

```
请求 1 → 192.168.1.100:8080
请求 2 → 192.168.1.101:8080
请求 3 → 192.168.1.100:8080
请求 4 → 192.168.1.101:8080
```

可以通过配置调整：
```yaml
spring:
  cloud:
    loadbalancer:
      ribbon:
        NFLoadBalancerRuleClassName: com.netflix.loadbalancer.RandomRule  # 随机
```

---

## 常见问题

### Q1: 服务发现不生效？

**检查步骤：**
```bash
# 1. 确认 Nacos 正常运行
curl http://127.0.0.1:8848/nacos

# 2. 确认服务已注册
访问 Nacos 控制台查看服务列表

# 3. 确认 Gateway 配置
# discovery.locator.enabled 必须为 true

# 4. 检查服务名大小写
# lower-case-service-id: true 时，使用小写服务名
```

### Q2: 如何查看当前路由规则？

```bash
# 查看网关路由
curl http://localhost:9090/actuator/gateway/routes

# 查看所有服务实例
curl http://localhost:9090/actuator/gateway/discovery
```

---

## 总结

### 当前系统使用：服务名自动转发 ⭐

| 特点 | 说明 |
|------|------|
| 配置简单 | 只需 `locator.enabled=true` |
| 自动发现 | 新服务自动可用 |
| 无需编码 | 零代码配置 |
| 动态更新 | 服务上线自动路由 |

### 转发规则

```
前端: http://gateway:9090/{服务名}/{接口路径}
       ↓
Gateway: 从 Nacos 获取 {服务名} 的实例
       ↓
后端: 负载均衡转发到 {服务名}/{接口路径}
```

**这就是微服务网关的标准实践！**
