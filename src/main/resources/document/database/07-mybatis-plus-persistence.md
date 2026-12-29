# MyBatis-Plus 与持久层

## 一、MyBatis-Plus 的定位与核心能力

MyBatis-Plus 是基于 MyBatis 的增强工具，主要目标是减少重复的持久层开发工作，同时保留 MyBatis 原有的 SQL 灵活性。

它提供的主要能力包括：

- BaseMapper：提供通用 CRUD 方法。
- IService：提供通用 Service 接口。
- ServiceImpl：提供通用 Service 实现。
- Wrapper：构建动态查询条件。
- 分页插件：自动处理分页查询。
- 乐观锁插件：支持基于版本号的并发更新。
- 逻辑删除：通过字段标记删除状态。
- 自动填充：自动设置创建时间、更新时间等字段。

MyBatis-Plus 并不是 ORM 的完全替代方案。复杂查询、关联查询和性能敏感 SQL 仍然可以通过 XML 或注解编写。

典型依赖关系：

```text
Controller
    |
    v
Service
    |
    v
Mapper
    |
    v
MyBatis-Plus
    |
    v
Database
```

## 二、Mapper 与 Service 的职责

Mapper 负责数据库交互，Service 负责业务逻辑与事务组织。

Mapper 示例：

```java
@Mapper
public interface UserMapper
        extends BaseMapper<User> {

    List<UserVO> selectUserOrders(
            @Param("userId") Long userId);
}
```

Service 示例：

```java
public interface UserService
        extends IService<User> {

    UserVO getUserDetail(Long id);

    void register(User user);
}
```

实现：

```java
@Service
public class UserServiceImpl
        extends ServiceImpl<UserMapper, User>
        implements UserService {

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void register(User user) {

        if (getById(user.getId()) != null) {
            throw new BusinessException("用户已存在");
        }

        save(user);
    }

    @Override
    public UserVO getUserDetail(Long id) {
        User user = getById(id);
        return UserVO.from(user);
    }
}
```

职责划分：

- Mapper：SQL 执行、数据库字段映射、复杂查询。
- Service：业务规则、事务控制、多个 Mapper 协作。
- Controller：参数接收、参数校验、响应封装。

常见错误是将复杂业务直接写入 Controller，或者在 Mapper 中实现大量业务判断。

此外，`BaseMapper` 已经提供通用 CRUD，不意味着所有 SQL 都应该使用通用方法。对于复杂关联查询，手写 SQL 往往更清晰，也更容易优化。

## 三、条件构造器 Wrapper

MyBatis-Plus 提供 QueryWrapper、LambdaQueryWrapper、UpdateWrapper 和 LambdaUpdateWrapper。

示例：

```java
LambdaQueryWrapper<User> wrapper =
        Wrappers.lambdaQuery();

wrapper.eq(User::getStatus, 1)
       .ge(User::getAge, 18)
       .like(User::getUsername, "tom")
       .orderByDesc(User::getCreateTime);

List<User> users = userMapper.selectList(wrapper);
```

LambdaQueryWrapper 的优势是通过方法引用获取字段，避免直接写字符串字段名，降低重构风险。

动态条件：

```java
LambdaQueryWrapper<User> wrapper =
        Wrappers.lambdaQuery();

wrapper.eq(
    request.getStatus() != null,
    User::getStatus,
    request.getStatus()
);

wrapper.like(
    StringUtils.hasText(request.getKeyword()),
    User::getUsername,
    request.getKeyword()
);
```

更新示例：

```java
LambdaUpdateWrapper<User> wrapper =
        Wrappers.lambdaUpdate();

wrapper.eq(User::getId, userId)
       .set(User::getStatus, 0);

userMapper.update(null, wrapper);
```

常见坑：

1. 不要将用户输入直接拼接到 SQL 字符串中。
2. `last()` 会直接追加 SQL 片段，必须严格控制输入。
3. 动态条件全部为空时，可能造成全表查询或更新。
4. `like` 通常会在匹配字段前后添加通配符，普通 B-Tree 索引可能无法有效利用。
5. 字段更新时要注意 null 值策略，不能假设所有 null 都会被更新。

生产代码中，对于批量更新尤其需要检查 WHERE 条件是否存在，避免误操作全表。

## 四、分页插件

分页插件能够根据数据库方言生成分页 SQL。

配置示例：

```java
@Configuration
public class MybatisPlusConfig {

    @Bean
    public MybatisPlusInterceptor
            mybatisPlusInterceptor() {

        MybatisPlusInterceptor interceptor =
                new MybatisPlusInterceptor();

        PaginationInnerInterceptor pagination =
                new PaginationInnerInterceptor(
                        DbType.POSTGRE_SQL);

        pagination.setMaxLimit(500L);

        interceptor.addInnerInterceptor(pagination);

        return interceptor;
    }
}
```

分页查询：

```java
Page<User> page =
        new Page<>(1, 20);

LambdaQueryWrapper<User> wrapper =
        Wrappers.lambdaQuery();

wrapper.eq(User::getStatus, 1)
       .orderByDesc(User::getCreateTime);

Page<User> result =
        userMapper.selectPage(page, wrapper);
```

分页结果通常包含：

- records：当前页数据。
- total：总记录数。
- current：当前页。
- size：每页大小。
- pages：总页数。

分页 SQL 通常包括数据查询和 COUNT 查询。对于复杂 SQL，COUNT 查询可能成为性能瓶颈。

深分页问题也需要注意。例如使用 `LIMIT 20 OFFSET 1000000` 时，数据库仍然可能需要扫描或跳过大量记录。

优化方式：

- 限制最大页码和每页数量。
- 使用基于主键或时间的游标分页。
- 为排序字段建立合理索引。
- 对复杂查询考虑单独优化 COUNT。

## 五、乐观锁

乐观锁适用于读多写少、冲突相对较少的业务场景。

MyBatis-Plus 的乐观锁插件通常通过版本号字段实现。

实体：

```java
@TableName("product")
public class Product {

    @TableId
    private Long id;

    private Integer stock;

    @Version
    private Integer version;
}
```

配置：

```java
@Bean
public MybatisPlusInterceptor interceptor() {

    MybatisPlusInterceptor interceptor =
            new MybatisPlusInterceptor();

    interceptor.addInnerInterceptor(
            new OptimisticLockerInnerInterceptor());

    return interceptor;
}
```

更新逻辑：

```java
Product product = productMapper.selectById(id);

product.setStock(product.getStock() - 1);

boolean success =
        productMapper.updateById(product) == 1;

if (!success) {
    throw new BusinessException("数据已被其他请求修改");
}
```

其核心 SQL 思想：

```sql
UPDATE product
SET stock = 9,
    version = 2
WHERE id = 100
  AND version = 1;
```

只有版本号仍然匹配时，更新才会成功。

注意：

- 版本字段必须正确维护。
- 更新失败需要根据业务决定重试还是返回冲突。
- 乐观锁不等于业务幂等。
- 高冲突场景可能导致大量重试。
- 读取和更新必须使用符合预期的事务与数据一致性策略。

## 六、逻辑删除

逻辑删除不会真正删除数据库记录，而是更新删除标记。

实体：

```java
@TableLogic
@TableField("deleted")
private Integer deleted;
```

配置：

```yaml
mybatis-plus:
  global-config:
    db-config:
      logic-delete-field: deleted
      logic-delete-value: 1
      logic-not-delete-value: 0
```

删除时，框架会将对应记录的删除标记更新为已删除状态。普通查询会自动过滤已删除记录。

优点：

- 支持数据恢复。
- 保留历史记录。
- 避免部分业务场景下的物理数据丢失。

风险：

1. 数据表持续增长。
2. 唯一索引可能与历史删除数据产生冲突。
3. 关联查询和手写 SQL 必须正确考虑删除标记。
4. 逻辑删除不等于数据归档。
5. 敏感数据删除仍可能需要真正清理。

对于需要支持同一用户多次注册的场景，可以根据数据库能力设计包含删除状态的唯一约束，或者采用其他业务唯一键方案。

## 七、事务传播行为

Spring 事务传播行为决定当前方法在已有事务时如何执行。

| 传播行为 | 含义 |
|---|---|
| REQUIRED | 有事务加入，没有事务则新建 |
| REQUIRES_NEW | 挂起当前事务，创建新事务 |
| SUPPORTS | 有事务则加入，没有则非事务执行 |
| NOT_SUPPORTED | 挂起当前事务，非事务执行 |
| MANDATORY | 必须存在事务，否则抛异常 |
| NEVER | 不允许存在事务，否则抛异常 |
| NESTED | 存在事务时创建嵌套事务或保存点 |

最常见的是 REQUIRED：

```java
@Transactional(
    propagation = Propagation.REQUIRED,
    rollbackFor = Exception.class
)
public void createOrder() {
    orderMapper.insert(order);
    stockService.deductStock();
}
```

REQUIRED 下，两个方法通常加入同一个事务，一个失败时整个事务回滚。

REQUIRES_NEW 适合需要独立提交的业务，例如某些审计记录。但如果外层事务回滚，独立事务中的记录仍可能保留，需要明确其业务意义。

NESTED 通常依赖数据库保存点实现，并非所有事务管理器都支持。

Spring 事务常见坑：

- 默认情况下，运行时异常和 Error 会触发回滚，受检异常默认不一定回滚。
- 同类内部方法调用可能绕过代理，导致事务注解不生效。
- 私有方法通常无法通过常规代理方式实现事务增强。
- 数据库事务无法自动回滚已经发送的 HTTP 请求或消息。
- 多数据源场景必须确认事务管理器和数据源绑定关系。

## 八、幂等与数据一致性

幂等是指同一个操作执行一次或多次，最终业务结果保持一致。

常见方案：

**1. 唯一业务流水号**

订单支付请求使用唯一流水号，数据库建立唯一索引，避免重复执行。

**2. 状态机控制**

例如订单只有处于待支付状态时才能转为已支付。

```sql
UPDATE orders
SET status = 'PAID'
WHERE id = ?
  AND status = 'WAIT_PAY';
```

根据受影响行数判断是否成功。

**3. Redis 防重**

利用 `SET key value NX EX` 实现短时间请求去重，但 Redis 防重通常不能完全替代数据库唯一约束。

**4. 消息消费幂等**

消息消费者记录业务消息 ID，避免重复消费产生重复扣款或重复发货。

跨数据库、Redis、消息队列等系统的一致性，不能仅靠一个本地事务保证。常见解决方式包括事务消息、Outbox 模式、Saga 和补偿机制。

## 九、N+1 查询问题

N+1 查询指先查询一批主表记录，再对每条记录单独执行一次关联查询。

例如：

```java
List<User> users = userMapper.selectList(null);

for (User user : users) {
    List<Order> orders =
            orderMapper.selectByUserId(user.getId());
}
```

假设查询到 100 个用户，总 SQL 次数可能达到 101 次。

优化方式：

**1. 批量查询**

```sql
SELECT *
FROM orders
WHERE user_id IN (...);
```

再根据 user_id 在内存中分组。

**2. JOIN 查询**

```sql
SELECT u.id, u.username,
       o.id AS order_id
FROM users u
LEFT JOIN orders o
ON u.id = o.user_id;
```

**3. 分页后批量查询关联数据**

先获取当前页用户，再批量查询这些用户的订单。

注意 JOIN 可能导致主表记录重复，需要合理处理一对多关系，也要避免一次性加载过多数据。

## 十、面试高频追问

**1. MyBatis-Plus 能否完全替代 MyBatis？**

不能。MyBatis-Plus 主要减少 CRUD 模板代码，复杂 SQL 仍然需要 MyBatis 的 XML 或注解能力。

**2. 乐观锁为什么需要版本号？**

版本号用于判断数据是否在读取后被其他事务修改，防止覆盖更新。

**3. REQUIRED 和 REQUIRES_NEW 的区别？**

前者加入当前事务，后者挂起当前事务并创建独立事务。

**4. 逻辑删除有什么缺点？**

数据持续增长，唯一约束和关联查询更复杂，历史数据清理也需要额外策略。

**5. 如何解决 N+1 查询？**

使用批量 IN 查询、JOIN 或分页后批量加载关联数据。

**6. 为什么数据库唯一索引仍然重要？**

应用层先查询再插入存在并发竞争，唯一索引能够在数据库层提供最终约束保障。

---

