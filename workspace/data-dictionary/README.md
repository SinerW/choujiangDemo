# 数据字典平台 Spring Cloud 微服务脚手架

> 基于 Spring Cloud 2021 + Spring Cloud Alibaba + Nacos 的微服务脚手架项目

## 📦 项目结构

```
data-dictionary-platform/
├── dictionary-gateway/     # Spring Cloud Gateway 网关服务（端口 9090）
│   ├── src/main/java/
│   │   └── com/sjzd/gateway/
│   │       ├── GatewayApplication.java       # 启动类
│   │       ├── filter/                        # 全局过滤器
│   │       │   ├── AuthGlobalFilter.java      # 鉴权过滤器
│   │       │   └── LoggingGlobalFilter.java   # 日志过滤器
│   │       └── config/                        # 配置类
│   └── src/main/resources/
│       └── application.yml                    # 配置文件
│
├── sjzd-org-api/           # 业务服务示例（端口 8080）
│   ├── src/main/java/
│   │   └── com/sjzd/business/
│   │       ├── BusinessApplication.java       # 启动类
│   │       ├── controller/                    # 控制器层
│   │       ├── service/                       # 服务层
│   │       ├── mapper/                        # 持久层
│   │       ├── entity/                        # 实体类
│   │       ├── common/                        # 公共类
│   │       └── config/                        # 配置类
│   └── src/main/resources/
│       ├── application.yml                    # 配置文件
│       └── sql/init.sql                      # 数据库初始化脚本
│
└── nacos-configs/           # Nacos 配置文件模板（需手动导入）
    ├── dictionary-gateway.yml
    ├── sjzd-org-api.yml
    └── sjzd-org-api-sentinel-flow-rules.json
```

## 🚀 快速启动

### 前置条件

1. **JDK 1.8+**
2. **Maven 3.6+**
3. **MySQL 8.0+**
4. **Redis**
5. **Nacos 2.x**（[下载地址](https://github.com/alibaba/nacos/releases)）

### 1. 启动 Nacos

```bash
# 单机模式启动 Nacos
cd nacos/bin
./startup.sh -m standalone

# 访问控制台：http://127.0.0.1:8848/nacos
# 默认账号密码：nacos/nacos
```

### 2. 导入 Nacos 配置

在 Nacos 控制台「配置管理」→「配置列表」中，依次导入以下配置：

| Data ID | Group | 格式 | 说明 |
|---|---|---|---|
| dictionary-gateway.yml | DEFAULT_GROUP | YAML | 网关配置 |
| sjzd-org-api.yml | DEFAULT_GROUP | YAML | 业务服务配置 |
| sjzd-org-api-sentinel-flow-rules | DEFAULT_GROUP | JSON | Sentinel 限流规则 |

或者直接复制 `nacos-configs/` 目录下的文件内容手动创建配置。

### 3. 初始化数据库

```bash
mysql -u root -p < sjzd-org-api/src/main/resources/sql/init.sql
```

默认账号密码：
- admin / 123456
- test / 123456

### 4. 启动 Redis

```bash
redis-server
```

### 5. 启动项目

```bash
# 方式一：IDEA 启动
# 依次启动：GatewayApplication → BusinessApplication

# 方式二：命令行启动
mvn clean package
java -jar dictionary-gateway/target/dictionary-gateway-1.0.0.jar
java -jar sjzd-org-api/target/sjzd-org-api-1.0.0.jar
```

### 6. 验证启动

| 服务 | 地址 | 说明 |
|---|---|---|
| 网关服务 | http://localhost:9090 | Gateway 入口 |
| 业务服务 | http://localhost:8080 | Business 服务 |
| 业务文档 | http://localhost:8080/doc.html | Knife4j 文档 |
| 健康检查 | http://localhost:8080/health | 健康检查 |

### 7. 测试接口

```bash
# 1. 用户注册（通过网关）
curl -X POST http://localhost:9090/api-business/user/register \
  -H "Content-Type: application/json" \
  -d '{
    "userCode": "demo",
    "userName": "演示用户",
    "password": "123456",
    "phone": "13800138002",
    "email": "demo@example.com"
  }'

# 2. 用户登录
curl -X POST http://localhost:9090/api-business/user/login \
  -d "userCode=admin&password=123456"

# 3. 查询用户信息
curl http://localhost:9090/api-business/user/info/admin
```

## 📚 技术栈

### 网关服务（dictionary-gateway）
| 技术 | 版本 | 说明 |
|---|---|---|
| Spring Cloud Gateway | 3.1.x | API 网关 |
| Nacos Discovery | 2021.0.5.0 | 服务注册发现 |
| Nacos Config | 2021.0.5.0 | 配置中心 |
| Spring Cloud Redis | — | 限流/缓存 |

### 业务服务（sjzd-org-api）
| 技术 | 版本 | 说明 |
|---|---|---|
| Spring Boot | 2.7.18 | 基础框架 |
| Spring Cloud Alibaba | 2021.0.5.0 | 微服务组件 |
| MyBatis-Plus | 3.5.3.2 | ORM 框架 |
| Druid | 1.2.20 | 数据库连接池 |
| Knife4j | 4.3.0 | API 文档 |
| Sentinel | 1.8.6 | 限流熔断 |
| OpenFeign | 3.1.x | 服务间调用 |

## 🔧 核心功能说明

### 网关路由

```yaml
# 请求：http://localhost:9090/api-business/user/login
# 网关处理后转发到：http://sjzd-org-api/user/login
spring.cloud.gateway.routes:
  - id: sjzd-org-api
    uri: lb://sjzd-org-api        # 从 Nacos 负载均衡
    predicates:
      - Path=/api-business/**       # 匹配路径
    filters:
      - StripPrefix=2               # 去掉前缀 /api-business
```

### 鉴权机制

网关 `AuthGlobalFilter` 实现：
1. 白名单路径直接放行
2. 其他路径验证 JWT Token
3. 验证通过后将用户信息放入 Header 传递给下游

```java
// 网关传递的用户信息
X-User-Code: admin
X-User-Name: 管理员
```

### 限流熔断

Sentinel 规则在 Nacos 中动态配置：
- `/user/login` 限流 10 QPS
- `/user/info/*` 限流 50 QPS

## 🛠 开发指南

### 添加新接口

1. **在 sjzd-org-api 添加 Controller**

```java
@Tag(name = "产品管理")
@RestController
@RequestMapping("/product")
public class ProductController {

    @Operation(summary = "查询产品列表")
    @GetMapping("/list")
    public Result<List<Product>> list() {
        return Result.success(productService.list());
    }
}
```

2. **在 gateway 添加路由规则（如需网关访问）**

```yaml
spring.cloud.gateway.routes:
  - id: business-demo
    uri: lb://business-demo
    predicates:
      - Path=/api-business/**
    filters:
      - StripPrefix=2
```

### 添加新服务

```bash
# 1. 复制 sjzd-org-api 模板
# 2. 修改 pom.xml 的 artifactId
# 3. 修改启动类名称
# 4. 在 Nacos 创建对应配置
# 5. 在 gateway 添加路由规则
```

## 📝 注意事项

1. **Nacos 必须先启动**，否则服务无法注册
2. **Redis 必须启动**，网关限流功能依赖 Redis
3. **MySQL 密码修改**：需同步修改 `sjzd-org-api.yml` 配置
4. **JWT 密钥**：生产环境请使用独立密钥
5. **生产环境关闭文档**：`knife4j.production: true`

## 🔗 相关链接

- [Spring Cloud 官方文档](https://spring.io/projects/spring-cloud)
- [Spring Cloud Alibaba 文档](https://github.com/alibaba/spring-cloud-alibaba)
- [Nacos 官方文档](https://nacos.io/zh-cn/docs/what-is-nacos.html)
- [Sentinel 官方文档](https://sentinelguard.io/zh-cn/)
- [Knife4j 官方文档](https://doc.xiaominfo.com/)

## 📄 License

MIT License
