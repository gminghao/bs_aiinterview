# HTTP、认证与 JWT

## 1. HTTP 基础与请求方法

HTTP（HyperText Transfer Protocol）是应用层协议，采用请求—响应模式，主要用于客户端与服务器之间的数据传输。HTTP 本身是无状态协议，即服务器不会自动记住不同请求之间的客户端状态。实际开发中通常结合 Cookie、Session、Token 等机制实现用户身份识别和状态管理。

HTTP 请求主要由请求行、请求头、请求体组成；响应主要由状态行、响应头、响应体组成。

常见 HTTP 方法：

| 方法 | 作用 | 特点 |
|---|---|---|
| GET | 获取资源 | 通常不修改服务器状态，具有安全性和幂等性 |
| POST | 创建资源或提交数据 | 通常不保证幂等 |
| PUT | 完整更新资源 | 通常具有幂等性 |
| PATCH | 部分更新资源 | 是否幂等取决于具体操作 |
| DELETE | 删除资源 | 通常具有幂等性 |
| HEAD | 获取响应头 | 不返回响应体 |
| OPTIONS | 查询通信选项 | 常用于 CORS 预检 |

需要理解两个重要概念：

- 安全性：请求不会产生预期之外的服务器状态修改。
- 幂等性：相同请求执行一次或多次，对服务器产生的最终效果相同。

例如，GET 查询订单不会修改订单状态，而 POST 创建订单如果没有幂等控制，重复提交可能产生多个订单。

PUT 和 PATCH 的区别也经常被问到：PUT 通常表示替换整个资源，PATCH 表示修改资源的部分字段。

## 2. HTTP 状态码

状态码用于描述服务器处理请求的结果，分为五类。

| 类别 | 含义 | 常见状态码 |
|---|---|---|
| 1xx | 信息响应 | 100 Continue |
| 2xx | 请求成功 | 200、201、204 |
| 3xx | 重定向 | 301、302、304 |
| 4xx | 客户端错误 | 400、401、403、404、409、429 |
| 5xx | 服务端错误 | 500、502、503、504 |

重点区分：

- 200 OK：请求成功，通常返回响应数据。
- 201 Created：资源创建成功。
- 204 No Content：请求成功，但没有响应体。
- 301 Moved Permanently：永久重定向。
- 302 Found：临时重定向。
- 304 Not Modified：资源未修改，可以使用缓存。
- 400 Bad Request：请求参数或格式不正确。
- 401 Unauthorized：缺少有效身份认证信息。
- 403 Forbidden：身份已识别，但没有访问权限。
- 404 Not Found：资源不存在。
- 409 Conflict：请求与当前资源状态冲突。
- 429 Too Many Requests：请求过于频繁。
- 500 Internal Server Error：服务器内部异常。
- 502 Bad Gateway：网关从上游收到无效响应。
- 503 Service Unavailable：服务暂时不可用。
- 504 Gateway Timeout：网关等待上游响应超时。

面试常见问题：401 和 403 有什么区别？

401 主要表示身份认证失败或认证信息无效；403 表示服务器理解请求，但拒绝执行，通常是权限不足。实际项目中需要保持统一的错误语义，避免客户端无法判断是否需要重新登录。

## 3. Cookie、Session 与 Bearer Token

### 3.1 Cookie

Cookie 是浏览器保存的小型数据，由服务器通过 Set-Cookie 响应头设置，浏览器在符合条件的后续请求中通过 Cookie 请求头自动携带。

常见属性：

- Expires、Max-Age：控制过期时间。
- Domain：控制适用域名。
- Path：控制适用路径。
- Secure：仅通过安全连接发送。
- HttpOnly：禁止 JavaScript 通过常规 Cookie API 读取。
- SameSite：控制跨站请求是否携带 Cookie。

Cookie 本身不是认证机制，只是一种客户端状态存储和传输机制。

### 3.2 Session

Session 是服务端保存的会话状态。用户登录成功后，服务端创建 Session，并将 Session ID 放入浏览器 Cookie。

典型流程：

1. 用户提交账号和认证信息。
2. 服务端验证身份。
3. 创建 Session，保存用户标识及相关状态。
4. 通过 Set-Cookie 返回 Session ID。
5. 浏览器后续请求自动携带 Cookie。
6. 服务端根据 Session ID 查询会话并识别用户。

优点是敏感会话数据保存在服务端，可以主动销毁会话。缺点是需要维护会话存储，分布式部署时需要共享 Session，例如使用 Redis。

### 3.3 Bearer Token

Bearer Token 是一种持有者凭证。客户端只要持有有效 Token，通常就可以访问对应资源。

常见传输形式：

```http
Authorization: Bearer <ACCESS_TOKEN>
```

它经常与 JWT 配合使用，但 Bearer Token 不等于 JWT，也可以使用随机生成的不透明字符串。

与 Session 相比，Token 可以减少服务端会话查询，但必须处理过期、撤销、泄露和权限变化等问题。

## 4. JWT 的结构与原理

JWT（JSON Web Token）是一种紧凑的令牌格式，常用于身份认证和信息传递。

JWT 通常由三部分组成：

```text
Header.Payload.Signature
```

### 4.1 Header

描述令牌类型和签名算法，例如：

```json
{
  "alg": "HS256",
  "typ": "JWT"
}
```

### 4.2 Payload

存储声明（Claims），常见字段：

| 字段 | 含义 |
|---|---|
| iss | 签发者 |
| sub | 令牌主体 |
| aud | 接收方 |
| exp | 过期时间 |
| nbf | 生效时间 |
| iat | 签发时间 |
| jti | 令牌唯一标识 |

Payload 可以包含用户 ID、角色等业务信息，但不应该放密码、私钥、敏感个人信息。

### 4.3 Signature

签名用于验证令牌内容是否被篡改。

以 HS256 为例：

```text
signature =
HMAC-SHA256(
    secret,
    Base64Url(header) + "." + Base64Url(payload)
)
```

JWT 的签名不等于加密。Header 和 Payload 通常只是 Base64URL 编码，任何拿到 JWT 的人都可能解码读取其中的内容。

### 4.4 JWT 验证流程

服务端验证 JWT 时至少需要：

1. 检查令牌结构是否合法。
2. 验证签名。
3. 校验允许使用的签名算法，不能无条件信任 Header 中的 alg。
4. 检查 exp 和 nbf。
5. 校验 iss 和 aud。
6. 根据业务要求检查用户状态、权限和令牌撤销状态。

Java 项目通常通过 Spring Security 配合 JWT 库完成认证过滤器和权限校验，不建议手动实现密码学算法。

## 5. JWT 失效、刷新与密钥管理

JWT 的主要问题是：一旦签发，服务端通常无法像删除 Session 一样直接让无状态 JWT 失效。

常见解决方案：

**方案一：短有效期 Access Token。**

Access Token 只具有较短的有效期，降低泄露后的风险。缺点是用户需要定期重新获取令牌。

**方案二：Refresh Token。**

Access Token 过期后，客户端使用 Refresh Token 请求新的 Access Token。

推荐流程：

1. 用户登录，获得 Access Token 和 Refresh Token。
2. 正常业务请求携带 Access Token。
3. Access Token 过期后使用 Refresh Token。
4. 服务端验证 Refresh Token 是否有效。
5. 签发新的 Access Token，必要时轮换 Refresh Token。
6. 退出登录时撤销 Refresh Token。

Refresh Token 应采用更严格的保护措施，通常需要服务端维护其状态，并支持轮换、撤销和重放检测。

**方案三：黑名单机制。**

将主动退出登录或被封禁的 JWT 对应的 jti 存入 Redis，验证时检查是否存在。

需要注意，黑名单会引入存储查询，牺牲一部分无状态特性。

**方案四：令牌版本号。**

用户维护 tokenVersion，签发令牌时记录版本号，验证时比较当前版本。修改密码或强制下线时递增版本号，使旧令牌失效。

### 密钥管理

密钥泄露会导致攻击者伪造令牌。

- 密钥不能写入公开代码仓库。
- 使用环境变量、密钥管理服务或安全配置中心。
- 生产环境与测试环境使用不同密钥。
- 定期轮换密钥。
- 支持多个密钥验证，通过 kid 选择对应密钥。
- 非对称算法场景下，私钥负责签名，公钥负责验证，公钥可以分发给多个服务。

## 6. CORS 跨域与 OPTIONS 预检

浏览器的同源策略限制不同源之间的脚本访问。同源要求协议、域名、端口都一致。

CORS（Cross-Origin Resource Sharing）通过 HTTP 响应头允许符合条件的跨域访问。

常见响应头：

```http
Access-Control-Allow-Origin: https://example.com
Access-Control-Allow-Methods: GET, POST, PUT, DELETE
Access-Control-Allow-Headers: Content-Type, Authorization
Access-Control-Allow-Credentials: true
```

浏览器遇到非简单请求时，可能先发送 OPTIONS 预检请求，询问服务器是否允许实际请求使用对应方法和请求头。

常见触发条件包括使用 Authorization 请求头、特定 Content-Type 或非简单 HTTP 方法。

需要注意：

- 预检请求不等于实际业务请求。
- OPTIONS 应在认证和权限过滤之前正确处理。
- 允许携带凭证时，Allow-Origin 不能使用通配符。
- CORS 是浏览器访问控制机制，不是服务端身份认证机制。
- Postman 或普通后端 HTTP 客户端通常不受浏览器同源策略限制。

## 7. HTTPS 与 TLS

HTTPS = HTTP + TLS，主要解决通信过程中的机密性、完整性和身份认证问题。

TLS 握手主要完成：

1. 客户端与服务端协商协议版本和密码套件。
2. 服务端提供证书。
3. 客户端验证证书的可信链、有效期和域名。
4. 双方通过密钥交换建立会话密钥。
5. 使用对称加密保护后续通信。

HTTPS 可以防止网络窃听和中间人篡改，但不能解决应用自身的越权访问、SQL 注入或 XSS 等问题。

生产环境还应正确配置证书续期、TLS 版本、Cookie Secure 属性以及反向代理与后端之间的传输保护。

## 8. Java 后端代码示例

使用 Spring Security 时，可以通过 SecurityFilterChain 配置接口认证和授权：

```java
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http) throws Exception {

        http
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session ->
                session.sessionCreationPolicy(
                    SessionCreationPolicy.STATELESS
                )
            )
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/auth/**").permitAll()
                .requestMatchers("/admin/**").hasRole("ADMIN")
                .anyRequest().authenticated()
            );

        return http.build();
    }
}
```

该配置只展示无状态安全策略和授权规则。实际 JWT 项目还需要配置 OAuth2 Resource Server 或自定义 JWT 认证过滤器，并完成签名、过期时间、Issuer 和 Audience 验证。是否关闭 CSRF 应结合认证凭证的传递方式判断，不能直接套用。

## 9. 高频面试追问

**1. JWT 为什么不能存储敏感信息？**

因为常规 JWT 的 Payload 仅进行编码，没有加密，持有者可以直接解码读取。

**2. JWT 如何实现主动退出登录？**

可以使用 Refresh Token 撤销、jti 黑名单、tokenVersion 或短期 Access Token 等方式。

**3. 为什么 JWT 不一定比 Session 更安全？**

安全性取决于密钥保护、存储方式、传输方式、过期策略和撤销机制。JWT 泄露后，在有效期内可能被直接重放。

**4. Cookie 和 JWT 是什么关系？**

Cookie 是浏览器存储与发送机制，JWT 是令牌格式。JWT 可以存放在 Cookie 中，也可以通过 Authorization 请求头传输。

**5. 为什么 CORS 预检可能导致接口失败？**

OPTIONS 请求可能被安全过滤器拦截，或者服务器没有返回正确的跨域许可响应头。

**6. HTTPS 能否防止 Token 被盗？**

HTTPS 能降低传输过程中被窃取的风险，但无法防止客户端恶意软件、XSS、日志泄露和终端存储泄露。

---
