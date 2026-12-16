# RAG 知识文档清单（13 篇）

真实文档在本地 `src/main/resources/document/` 下，不进 Git；本表只作清单与状态记录。

| # | 文件 | 标题 | 要点 | category（按源码推断） | 汉字数 |
|---|---|---|---|---|---|
| 1 | `java-core/01-java-basics-oop.md` | Java 基础与面向对象 | 基本类型、封装继承多态、equals+hashCode、接口与抽象类、不可变对象、异常处理 | Java Core | 1850 |
| 2 | `java-core/02-collections-generics.md` | 集合框架与泛型 | List/Set/Map 选型、HashMap 结构与扩容、并发集合、泛型上下界与类型擦除 | Java Core | 2749 |
| 3 | `concurrency/03-threads-locks.md` | Java 并发编程 | 线程生命周期、可见性/原子性、synchronized 与显式锁、线程池、死锁排查 | Concurrency | 2453 |
| 4 | `jvm/04-jvm-memory-gc.md` | JVM 内存与垃圾回收 | 运行时数据区、对象生命周期、GC 器比较、OOM 与泄漏排查、GC 日志 | Java Core | 2984 |
| 5 | `spring/05-spring-core-boot.md` | Spring 核心与 Spring Boot | IoC/DI、Bean 生命周期、自动配置、条件装配、启动流程、启动失败排查 | Spring | 2239 |
| 6 | `spring/06-spring-mvc-validation.md` | Spring MVC、校验与统一异常处理 | 参数绑定、REST 状态码、校验、统一返回体、全局异常处理、文件上传限制 | Spring | 2072 |
| 7 | `database/07-mybatis-plus-persistence.md` | MyBatis-Plus 与持久层 | Mapper/Service 职责、条件构造器、分页、事务传播、幂等、N+1 查询 | Database | 1983 |
| 8 | `database/08-postgresql-sql-index.md` | PostgreSQL、SQL 与索引 | 连接与聚合、执行计划、事务隔离与锁、索引失效、pgvector 向量字段 | Database | 2145 |
| 9 | `redis/09-redis-redisson.md` | Redis 与 Redisson | 五种数据结构、过期与淘汰、缓存一致性、分布式锁、穿透/击穿/雪崩 | Redis | 2870 |
| 10 | `network/10-http-auth-jwt.md` | HTTP、认证与 JWT | 方法与状态码、Cookie/Session/Bearer、JWT 组成与失效、密钥管理、跨域预检 | Network | 2405 |
| 11 | `system-design/11-web-system-design.md` | Web 系统设计 | 模块拆分、API/DB/缓存/异步、限流幂等、日志与可观测性、容量估算 | System Design | 2653 |
| 12 | `distributed/12-distributed-basics.md` | 分布式基础 | CAP/BASE、一致性、幂等、分布式事务、超时重试熔断、分布式 ID | System Design | 3107 |
| 13 | `ai/13-spring-ai-rag.md` | Spring AI Alibaba 与 RAG 应用 | 文档加载/切分、向量化与检索、top-k 与阈值、检索失败处理、SSE 流式 | Spring | 2892 |

汉字数为正文汉字统计（不含代码与标点），合计 32402 字；第 1 篇补写后为 1850 字，其余为落盘时统计值。

## 文件名修正记录（相对综合规划原表）

- 第 7 篇由 `07-mybatis-plus-transactions.md` 改为 `07-mybatis-plus-persistence.md`：原名含 `transaction`，按源码顺序会先命中 Spring，不是 Database。
- 第 11 篇由 `11-java-web-system-design.md` 改为 `11-web-system-design.md`：原名含 `java`，按源码顺序会先命中 Java Core，不是 System Design。

## 状态

- 13 篇已全部落盘，单 `#` 标题、代码块闭合、无非 Markdown 标记、无真实凭据。
- 模型初稿（gpt-5.6-luna）曾截断 05、09、13 三篇，已单独重写补齐；gpt-6.1-sol 抽查结论见自查报告。
- 待联调：后端启动后验证扫描/切分/向量写入日志（维度 1024）、`force-reload` 恢复 `false`、面试接口有/无文档对照验证。
