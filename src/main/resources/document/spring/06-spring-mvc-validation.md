# Spring MVC、校验与统一异常处理

## 一、Spring MVC 核心架构与请求处理流程

Spring MVC 是 Spring Framework 提供的 Web MVC 框架，基于 Servlet API 实现，采用请求驱动的 MVC 设计模式。核心思想是将请求接收、业务处理和结果响应分离，降低各层之间的耦合。

核心组件包括：

- DispatcherServlet：前端控制器，负责接收所有符合映射规则的请求，并协调后续处理流程。
- HandlerMapping：根据请求路径、请求方法等信息查找对应的处理器。
- HandlerAdapter：适配不同类型的 Handler，执行具体的 Controller 方法。
- Controller：接收请求参数，调用业务层完成业务处理。
- HttpMessageConverter：负责 HTTP 消息与 Java 对象之间的转换，例如 JSON 序列化和反序列化。
- ViewResolver：视图解析器，主要用于传统页面渲染。
- HandlerExceptionResolver：处理请求处理过程中产生的异常。

一次典型请求的处理过程：

1. 客户端发送 HTTP 请求。
2. DispatcherServlet 接收请求。
3. HandlerMapping 查找匹配的 Controller 方法。
4. HandlerAdapter 调用 Controller。
5. Controller 调用 Service，完成业务逻辑。
6. 返回结果后，通过 HttpMessageConverter 转换为 JSON。
7. DispatcherServlet 将响应写回客户端。

在使用 `@RestController` 时，返回对象通常通过消息转换器序列化为 JSON，不需要经过视图解析器。

`@RestController` 相当于 `@Controller` 与 `@ResponseBody` 的组合。

## 二、参数绑定与数据转换

Spring MVC 支持多种请求参数绑定方式，不同注解适用于不同的数据来源。

| 注解 | 参数来源 | 典型场景 |
|---|---|---|
| `@RequestParam` | URL 查询参数、表单参数 | 分页、筛选 |
| `@PathVariable` | URL 路径变量 | 查询资源详情 |
| `@RequestBody` | HTTP 请求体 | JSON 提交 |
| `@RequestHeader` | HTTP 请求头 | Token、客户端信息 |
| `@CookieValue` | Cookie | 会话信息 |
| `@ModelAttribute` | 请求参数或模型属性 | 表单对象绑定 |

示例：

```java
@RestController
@RequestMapping("/users")
public class UserController {

    @GetMapping("/{id}")
    public UserVO detail(
            @PathVariable Long id,
            @RequestParam(defaultValue = "false")
            Boolean includeRoles) {
        return userService.detail(id, includeRoles);
    }

    @PostMapping
    public UserVO create(
            @Valid @RequestBody CreateUserRequest request) {
        return userService.create(request);
    }
}
```

需要注意：

1. `@RequestParam` 默认情况下参数必填，可以通过 `required = false` 设置为可选。
2. `defaultValue` 可以提供默认值，同时会使参数不再强制必填。
3. `@RequestBody` 通常依赖 JSON 消息转换器，Content-Type 不匹配时可能出现 415 错误。
4. 参数类型无法转换时，可能抛出 `MethodArgumentTypeMismatchException`。
5. JSON 请求体格式错误可能导致 `HttpMessageNotReadableException`。

参数绑定不是业务校验。即使参数成功绑定，也不意味着参数符合业务规则。

## 三、RESTful 设计与 HTTP 状态码

RESTful API 强调以资源为中心，通过 HTTP 方法表达操作意图。

| HTTP 方法 | 典型用途 |
|---|---|
| GET | 查询资源 |
| POST | 创建资源或执行非幂等操作 |
| PUT | 整体替换资源 |
| PATCH | 局部更新资源 |
| DELETE | 删除资源 |

常见 HTTP 状态码：

- 200 OK：请求成功。
- 201 Created：资源创建成功。
- 204 No Content：请求成功，但没有响应体。
- 400 Bad Request：请求参数错误。
- 401 Unauthorized：身份认证失败或缺少有效认证信息。
- 403 Forbidden：已识别请求主体，但没有访问权限。
- 404 Not Found：资源不存在。
- 409 Conflict：资源状态冲突，例如唯一约束冲突。
- 415 Unsupported Media Type：请求媒体类型不支持。
- 422 Unprocessable Content：请求格式正确，但语义或业务校验失败。
- 500 Internal Server Error：服务器内部错误。

常见面试坑是混淆 401 和 403。401 主要表示认证未通过，403 表示权限不足。

RESTful 设计还应考虑幂等性。GET、PUT、DELETE 在语义上具有幂等性，POST 通常不保证幂等。接口实际实现仍需要考虑重复请求、并发更新和网络重试。

## 四、Bean Validation 参数校验

Bean Validation 是 Java Bean 参数校验规范，常见实现为 Hibernate Validator。

常见约束注解：

| 注解 | 作用 |
|---|---|
| `@NotNull` | 不能为 null |
| `@NotBlank` | 字符串不能为 null、空字符串或纯空白 |
| `@NotEmpty` | 集合、字符串等不能为 null 或空 |
| `@Size` | 限制字符串、集合大小 |
| `@Min` | 最小数值 |
| `@Max` | 最大数值 |
| `@Email` | 邮箱格式校验 |
| `@Pattern` | 正则表达式校验 |
| `@Positive` | 必须为正数 |

示例：

```java
public class CreateUserRequest {

    @NotBlank(message = "用户名不能为空")
    @Size(min = 3, max = 30)
    private String username;

    @NotBlank(message = "邮箱不能为空")
    @Email(message = "邮箱格式不正确")
    private String email;

    @NotNull
    @Min(1)
    @Max(120)
    private Integer age;

    // getter、setter
}
```

Controller 中使用：

```java
@PostMapping
public Result<Long> create(
        @Valid @RequestBody CreateUserRequest request) {
    return Result.success(userService.create(request));
}
```

对于嵌套对象，需要在字段上添加 `@Valid`：

```java
public class OrderRequest {

    @NotNull
    @Valid
    private AddressRequest address;
}
```

对于集合中的元素，也可以使用级联校验：

```java
public class BatchRequest {

    @NotEmpty
    private List<@Valid CreateUserRequest> users;
}
```

分组校验适合新增和修改场景使用不同规则：

```java
public interface CreateGroup {}

public interface UpdateGroup {}

public class UserRequest {

    @Null(groups = CreateGroup.class)
    @NotNull(groups = UpdateGroup.class)
    private Long id;

    @NotBlank(groups = {
        CreateGroup.class,
        UpdateGroup.class
    })
    private String username;
}
```

调用时：

```java
@PostMapping
public void create(
        @Validated(CreateGroup.class)
        @RequestBody UserRequest request) {
    userService.create(request);
}
```

注意：`@Valid` 用于触发级联校验，`@Validated` 是 Spring 提供的增强注解，支持校验分组。

另外，Controller 参数校验失败与 Service 方法参数校验失败的异常类型可能不同。使用方法级校验时，还需要正确启用相应的校验机制。

## 五、统一返回体设计

统一返回体能够规范前后端交互格式，减少前端对不同接口响应结构的适配成本。

常见设计：

```java
public class Result<T> {

    private Integer code;
    private String message;
    private T data;
    private Long timestamp;

    public static <T> Result<T> success(T data) {
        Result<T> result = new Result<>();
        result.code = 0;
        result.message = "success";
        result.data = data;
        result.timestamp = System.currentTimeMillis();
        return result;
    }

    public static <T> Result<T> fail(
            Integer code, String message) {
        Result<T> result = new Result<>();
        result.code = code;
        result.message = message;
        result.timestamp = System.currentTimeMillis();
        return result;
    }
}
```

需要区分业务状态码和 HTTP 状态码。

例如，HTTP 200 表示请求在 HTTP 层成功，但业务状态码可能表示余额不足、库存不足等业务失败。

不建议所有异常都返回 HTTP 200。对于认证失败、权限不足、资源不存在和服务器内部错误，应尽量使用正确的 HTTP 状态码。

对于文件下载、流式响应和第三方回调等场景，也不一定适合使用统一 JSON 返回体。

## 六、全局异常处理

Spring MVC 可以使用 `@RestControllerAdvice` 配合 `@ExceptionHandler` 实现统一异常处理。

示例：

```java
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Result<Void>> handleValidation(
            MethodArgumentNotValidException ex) {

        String message = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(error -> error.getField()
                        + ":" + error.getDefaultMessage())
                .findFirst()
                .orElse("参数校验失败");

        return ResponseEntity.badRequest()
                .body(Result.fail(400, message));
    }

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<Result<Void>> handleBusiness(
            BusinessException ex) {

        return ResponseEntity
                .status(ex.getHttpStatus())
                .body(Result.fail(
                        ex.getCode(), ex.getMessage()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Result<Void>> handleUnknown(
            Exception ex) {

        log.error("系统发生未知异常", ex);

        return ResponseEntity
                .internalServerError()
                .body(Result.fail(500, "系统繁忙"));
    }
}
```

异常处理原则：

1. 优先处理已知业务异常。
2. 再处理参数校验、类型转换等框架异常。
3. 最后兜底处理未知异常。
4. 不向客户端返回 SQL、堆栈、密码和内部系统信息。
5. 服务端完整记录异常日志，包含必要的请求上下文。
6. 对敏感字段进行脱敏，避免日志泄漏。

`@ControllerAdvice` 也可以用于全局数据绑定和模型增强，`@RestControllerAdvice` 则额外具有响应体语义。

常见异常包括：

- `MethodArgumentNotValidException`：请求体对象校验失败。
- `BindException`：传统参数绑定或模型对象校验失败。
- `ConstraintViolationException`：约束违反，常见于方法级校验。
- `MethodArgumentTypeMismatchException`：参数类型转换失败。
- `HttpMessageNotReadableException`：请求体无法读取或反序列化。

## 七、文件上传限制

Spring MVC 通常通过 MultipartResolver 处理文件上传，Spring Boot 自动配置中常见配置项：

```yaml
spring:
  servlet:
    multipart:
      enabled: true
      max-file-size: 10MB
      max-request-size: 20MB
      file-size-threshold: 2KB
```

Controller 示例：

```java
@PostMapping("/upload")
public Result<String> upload(
        @RequestParam("file") MultipartFile file)
        throws IOException {

    if (file.isEmpty()) {
        throw new BusinessException("文件不能为空");
    }

    String originalName = file.getOriginalFilename();

    // 实际项目应校验文件类型、大小和内容
    String path = fileService.save(file);

    return Result.success(path);
}
```

安全注意事项：

- 限制单文件大小和请求总大小。
- 不信任客户端提供的文件名和 Content-Type。
- 使用文件内容识别真实类型。
- 使用随机文件名，防止路径穿越和覆盖。
- 上传目录不应直接执行脚本。
- 对图片、压缩包等文件进行必要的安全检查。
- 大文件优先采用对象存储、分片上传或流式处理。

超出上传限制时，可能触发 `MaxUploadSizeExceededException`，应统一转换为明确的错误响应。

## 八、过滤器与拦截器的区别

过滤器和拦截器都可以实现请求预处理和后处理，但执行位置和适用范围不同。

| 对比项 | Filter | HandlerInterceptor |
|---|---|---|
| 所属规范 | Servlet | Spring MVC |
| 执行位置 | Servlet 容器层 | DispatcherServlet 内部 |
| 作用对象 | Servlet 请求 | Handler 请求 |
| 是否依赖 Spring MVC | 否 | 是 |
| 常见用途 | 编码、跨域、请求包装 | 登录检查、业务权限、审计 |

过滤器主要通过 `doFilter` 实现：

```java
public class RequestFilter implements Filter {

    @Override
    public void doFilter(
            ServletRequest request,
            ServletResponse response,
            FilterChain chain)
            throws IOException, ServletException {

        long start = System.currentTimeMillis();

        try {
            chain.doFilter(request, response);
        } finally {
            log.info("请求耗时: {}ms",
                    System.currentTimeMillis() - start);
        }
    }
}
```

拦截器主要包含三个生命周期方法：

- `preHandle`：Controller 执行前调用，返回 false 可以终止处理。
- `postHandle`：Controller 执行后、视图渲染前调用。
- `afterCompletion`：请求完成后调用，通常用于资源清理。

注意，`postHandle` 对于已经通过 `@ResponseBody` 写入响应的场景，并不适合承担响应体修改职责。

过滤器可以覆盖更广泛的 Servlet 请求，拦截器则能够获得 Handler 信息。认证体系也可以结合 Spring Security 实现，不应简单依赖自定义拦截器完成所有安全控制。

## 九、面试高频追问

**1. `@RequestBody` 和 `@RequestParam` 有什么区别？**

前者主要读取 HTTP 请求体，通过消息转换器反序列化；后者主要读取查询参数或表单参数。

**2. `@Valid` 和 `@Validated` 有什么区别？**

`@Valid` 来自 Bean Validation 规范，支持级联校验；`@Validated` 是 Spring 扩展，支持分组校验。

**3. 为什么需要全局异常处理？**

统一错误格式、集中记录日志、隔离内部异常细节，并减少 Controller 中重复的异常处理代码。

**4. Filter 和 Interceptor 谁先执行？**

通常 Filter 先执行，之后进入 DispatcherServlet，匹配 Handler 后执行拦截器。

**5. 业务异常应该返回 200 还是 500？**

取决于异常语义。业务规则冲突可以使用 409，参数错误可以使用 400，系统故障则使用 500。不能将所有异常都视为服务器内部错误。

**6. 文件上传为什么不能只检查后缀名？**

文件名和 Content-Type 都可以被伪造，应结合文件内容识别、大小限制和安全扫描。

---

