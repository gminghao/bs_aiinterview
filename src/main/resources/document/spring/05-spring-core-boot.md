# Spring 核心与 Spring Boot

## 一、IoC 与 DI 原理

**IoC（控制反转）**是 Spring 的核心思想，指对象的创建、依赖关系维护和生命周期管理由开发者转交给 Spring 容器负责。传统开发中，业务对象通过 `new` 创建依赖，容易产生强耦合；使用 IoC 后，对象由容器统一管理，降低模块之间的依赖。

**DI（依赖注入）**是 IoC 的具体实现方式，即容器在创建 Bean 时，将其所依赖的对象注入到目标对象中。

Spring IoC 的基本流程：

1. 读取配置，包括注解、Java 配置类和 XML 配置。
2. 解析 Bean 定义，生成 BeanDefinition。
3. 将 BeanDefinition 注册到 BeanFactory。
4. 根据需要创建 Bean，完成依赖注入。
5. 执行初始化及后置处理。
6. 将 Bean 放入容器，供其他对象使用。

常见注入方式：

- **构造器注入**：通过构造方法注入依赖，适合必需依赖，便于保证对象不可变，也方便单元测试。
- **Setter 注入**：通过 Setter 方法注入，适合可选依赖或需要动态调整的依赖。
- **字段注入**：使用 `@Autowired` 直接注入字段，代码简洁，但不利于单元测试和对象不可变性。

实际开发优先推荐构造器注入。

代码示例一：构造器注入。

```java
@Repository
public class UserRepository {
    public void save() {
        System.out.println("save user");
    }
}

@Service
public class UserService {

    private final UserRepository repository;

    public UserService(UserRepository repository) {
        this.repository = repository;
    }

    public void register() {
        repository.save();
    }
}
```

Spring 会自动识别构造器依赖，并从容器中查找对应 Bean 完成注入。

---

## 二、Bean 生命周期

Bean 生命周期是 Spring 面试中的高频考点。主要过程如下：

1. **实例化**：Spring 根据 BeanDefinition 创建 Bean 实例，通常通过构造器或工厂方法完成。
2. **属性注入**：通过依赖注入填充 Bean 的属性和依赖对象。
3. **Aware 回调**：如果 Bean 实现了相关 Aware 接口，容器会注入对应资源，例如：
   - `BeanNameAware`：获取 Bean 名称。
   - `BeanFactoryAware`：获取 BeanFactory。
   - `ApplicationContextAware`：获取 ApplicationContext。
4. **初始化前处理**：执行 `BeanPostProcessor.postProcessBeforeInitialization()`。
5. **初始化**：
   - 执行 `@PostConstruct` 方法。
   - 执行 `InitializingBean.afterPropertiesSet()`。
   - 执行自定义 `initMethod`。
6. **初始化后处理**：执行 `BeanPostProcessor.postProcessAfterInitialization()`，可能返回代理对象。
7. **Bean 就绪**：正常参与业务调用。
8. **销毁**：容器关闭时执行 `@PreDestroy`、`DisposableBean.destroy()` 和自定义 `destroyMethod`。

注意：初始化方法的具体执行顺序需要结合后置处理器区分。`@PostConstruct` 通常由相关 BeanPostProcessor 在初始化阶段处理。

另外，原型作用域的 Bean 由 Spring 创建并交付使用后，容器通常不负责其完整销毁流程。

---

## 三、Bean 作用域与循环依赖

### 1. Bean 作用域

Spring 常见 Bean 作用域：

| 作用域 | 说明 |
|---|---|
| singleton | 单例，默认作用域，一个 IoC 容器中对应一个实例 |
| prototype | 每次从容器获取时创建新实例 |
| request | 每个 HTTP 请求对应一个实例 |
| session | 每个 HTTP Session 对应一个实例 |
| application | 每个 ServletContext 对应一个实例 |
| websocket | 每个 WebSocket 会话对应一个实例 |

需要注意，singleton 不代表整个 JVM 全局唯一，而是同一个 Spring 容器中对应一个实例。

### 2. 循环依赖

循环依赖指两个或多个 Bean 相互依赖，例如：

- A 依赖 B。
- B 又依赖 A。

Spring 对部分单例 Bean 的 setter/字段注入循环依赖提供支持，主要依靠三级缓存机制：

- 一级缓存 `singletonObjects`：存放完全初始化的单例 Bean。
- 二级缓存 `earlySingletonObjects`：存放提前暴露的早期 Bean 引用。
- 三级缓存 `singletonFactories`：存放用于生成早期引用的对象工厂。

大致过程：

1. 创建 A 实例。
2. 将 A 的早期引用工厂放入三级缓存。
3. A 注入 B，开始创建 B。
4. B 注入 A 时，从三级缓存获取 A 的早期引用。
5. B 完成初始化。
6. A 完成初始化，最终进入一级缓存。

但并非所有循环依赖都能解决：

- 构造器循环依赖无法通过提前暴露实例解决。
- prototype Bean 的循环依赖不受单例三级缓存机制支持。
- 存在 AOP 代理时，还需要考虑早期引用与最终代理对象的一致性。

实际项目应尽量通过合理拆分职责、引入中间服务等方式消除循环依赖。

---

## 四、Spring Boot 自动配置与条件装配

Spring Boot 的核心优势之一是自动配置（Auto Configuration），通过约定和条件判断减少手动配置。

自动配置主要依赖：

- `@SpringBootApplication`：Spring Boot 启动入口注解。
- `@EnableAutoConfiguration`：启用自动配置。
- `@Import`：导入自动配置相关选择器。
- `AutoConfigurationImportSelector`：筛选符合条件的自动配置类。

Spring Boot 3.x 主要通过依赖中的 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` 文件加载自动配置候选类。

常见条件注解：

- `@ConditionalOnClass`：指定类存在于 classpath 时才装配。
- `@ConditionalOnMissingBean`：容器中不存在指定 Bean 时才装配，方便用户自定义覆盖默认实现。
- `@ConditionalOnBean`：存在指定 Bean 时才装配。
- `@ConditionalOnProperty`：配置文件中的指定属性满足条件时才装配。
- `@ConditionalOnMissingClass`：指定类不存在时才装配。

代码示例二：条件自动配置。

```java
@Configuration
@ConditionalOnClass(UserService.class)
public class UserAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public UserService userService() {
        return new UserService();
    }
}
```

含义：只有当 `UserService` 类存在时，配置才生效；如果容器中没有用户自定义的 `UserService` Bean，Spring 才创建默认实例。

自动配置并不是无条件创建 Bean，而是根据类路径、已有 Bean 和配置属性等条件决定是否生效。

---

## 五、Spring Boot 启动流程

Spring Boot 启动入口通常如下：

```java
@SpringBootApplication
public class Application {

    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }
}
```

主要启动过程：

1. **创建 SpringApplication**：推断应用类型，加载初始化器和监听器等。
2. **准备 Environment**：读取命令行参数、配置文件、环境变量等，构建应用环境。
3. **创建 ApplicationContext**：根据应用类型创建对应容器，例如 Servlet Web 应用通常使用 AnnotationConfigServletWebServerApplicationContext。
4. **准备上下文**：注册必要的 BeanDefinition，配置环境和相关组件。
5. **加载 Bean 定义**：解析启动类、组件扫描结果及自动配置类。
6. **刷新容器**：执行 `refresh()`，完成 BeanFactory 准备、BeanFactory 后置处理器执行、Bean 实例化及初始化等。
7. **启动 Web 服务器**：创建并启动内嵌 Tomcat、Jetty 等服务器。
8. **发布启动完成事件**：执行相关监听器和 Runner。

其中，`CommandLineRunner` 和 `ApplicationRunner` 通常在容器刷新完成后、应用启动完成事件发布前执行，适合执行初始化业务任务。

面试时需要明确：Spring Boot 并不是替代 Spring，而是在 Spring 基础上提供自动配置、Starter 依赖管理和内嵌服务器等能力。

---

## 六、Spring Boot 启动失败常见排查

启动失败时，应优先查看控制台异常堆栈，重点关注最底层的 `Caused by`，找到真正的异常原因。

常见问题及排查方式：

1. **端口冲突**：出现 `Port already in use`，检查端口占用情况，修改 `server.port` 或释放端口。
2. **Bean 创建失败**：出现 `BeanCreationException`，检查构造器、依赖注入、初始化方法和 Bean 配置。
3. **循环依赖**：出现 `BeanCurrentlyInCreationException`，检查是否存在相互依赖，优先调整设计。
4. **Bean 不存在**：出现 `NoSuchBeanDefinitionException`，检查组件扫描路径、配置类是否生效及条件装配是否满足。
5. **多个 Bean 冲突**：出现 `NoUniqueBeanDefinitionException`，检查是否存在多个同类型 Bean，必要时使用 `@Primary` 或 `@Qualifier`。
6. **配置错误**：检查 YAML 缩进、属性名称、环境变量及配置文件加载顺序。
7. **数据库连接失败**：检查 JDBC URL、用户名、密码、驱动依赖、网络和数据库服务状态。
8. **依赖版本冲突**：使用 Maven `dependency:tree` 检查依赖树，避免不兼容的组件版本。

建议开启 `debug=true`，查看自动配置条件评估报告，判断自动配置类为何生效或未生效。

---

## 七、AOP 面向切面编程

AOP（Aspect-Oriented Programming）是一种面向切面编程思想，用于将日志、事务、权限校验、性能监控等横切关注点从业务逻辑中分离出来。

核心概念：

- **Aspect（切面）**：横切逻辑的封装。
- **Join Point（连接点）**：可以被增强的位置，Spring AOP 中主要是方法执行。
- **Pointcut（切入点）**：定义需要增强的方法范围。
- **Advice（通知）**：增强逻辑，包括前置、后置、环绕、返回和异常通知。
- **Target（目标对象）**：被增强的原始对象。
- **Proxy（代理对象）**：封装增强逻辑的代理对象。

Spring AOP 主要基于代理实现：

- JDK 动态代理：基于接口创建代理。
- CGLIB：通过生成目标类的子类实现代理。

需要注意，Spring AOP 默认采用代理模式，目标对象内部通过 `this` 调用自身方法时，通常不会经过代理，因此可能导致事务或其他增强失效。

---

## 八、面试追问

1. **IoC 和 DI 有什么区别？为什么推荐构造器注入？**

   IoC 是控制反转思想，DI 是实现 IoC 的具体方式。构造器注入能够明确表达必需依赖，方便测试，并有利于实现不可变对象。

2. **Spring 为什么使用三级缓存解决循环依赖？**

   三级缓存通过对象工厂提前暴露 Bean 引用，并支持必要时生成早期代理，解决部分单例属性注入循环依赖问题。

3. **BeanPostProcessor 和 BeanFactoryPostProcessor 有什么区别？**

   BeanFactoryPostProcessor 主要处理 BeanDefinition 和 BeanFactory 配置；BeanPostProcessor 主要在 Bean 初始化前后对 Bean 实例进行处理。

4. **@ConditionalOnMissingBean 有什么作用？**

   当容器中不存在指定类型或名称的 Bean 时才创建默认 Bean，使自动配置具有可扩展性，允许用户自定义实现覆盖默认配置。

5. **为什么 Spring 事务在同类方法内部调用时可能失效？**

   Spring 声明式事务通常通过 AOP 代理实现，同类内部调用没有经过代理对象，因此事务拦截器无法执行。可以通过调整调用结构，让调用经过代理对象解决。
