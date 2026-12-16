# PostgreSQL、SQL 与索引

## 一、PostgreSQL 核心特点

PostgreSQL 是功能丰富的关系型数据库，支持标准 SQL、事务、复杂查询、JSON、全文检索、扩展机制和多种索引类型。

其主要特点：

- 支持 ACID 事务。
- 支持 MVCC 多版本并发控制。
- 支持丰富的数据类型，包括 JSONB、数组、UUID 和网络地址。
- 支持窗口函数、CTE、递归查询。
- 支持 B-Tree、GIN、GiST、BRIN 等索引。
- 支持扩展，例如 pgvector。
- 支持复杂执行计划分析。

PostgreSQL 采用进程模型处理连接，每个客户端连接通常对应一个服务端进程。因此，连接数过多会增加系统资源消耗，生产环境通常会结合连接池使用。

## 二、SQL 连接与聚合

SQL JOIN 用于组合多个表的数据。

常见连接：

| 类型 | 作用 |
|---|---|
| INNER JOIN | 只返回两表匹配的记录 |
| LEFT JOIN | 保留左表全部记录 |
| RIGHT JOIN | 保留右表全部记录 |
| FULL OUTER JOIN | 保留两表全部记录 |
| CROSS JOIN | 笛卡尔积 |

示例：

```sql
SELECT
    u.id,
    u.username,
    o.order_no
FROM users u
LEFT JOIN orders o
    ON u.id = o.user_id;
```

LEFT JOIN 会保留没有订单的用户，其订单字段为 NULL。

聚合查询：

```sql
SELECT
    user_id,
    COUNT(*) AS order_count,
    SUM(amount) AS total_amount,
    AVG(amount) AS avg_amount
FROM orders
WHERE status = 'PAID'
GROUP BY user_id
HAVING COUNT(*) >= 2;
```

WHERE 在分组之前过滤记录，HAVING 在分组之后过滤聚合结果。

常见聚合函数：

- COUNT：计数。
- SUM：求和。
- AVG：平均值。
- MAX：最大值。
- MIN：最小值。

注意 `COUNT(*)` 和 `COUNT(column)` 的区别：前者统计行数，后者忽略该字段为 NULL 的记录。

还需要注意 LEFT JOIN 的条件位置：

```sql
SELECT u.id, o.id
FROM users u
LEFT JOIN orders o
    ON u.id = o.user_id
   AND o.status = 'PAID';
```

如果把 `o.status = 'PAID'` 放入 WHERE，可能过滤掉右表为空的记录，使结果接近 INNER JOIN。

## 三、执行计划 EXPLAIN

SQL 是否高效不能只看 SQL 长度，需要分析数据库执行计划。

PostgreSQL 常用命令：

```sql
EXPLAIN
SELECT *
FROM orders
WHERE user_id = 100;
```

查看实际执行情况：

```sql
EXPLAIN (ANALYZE, BUFFERS)
SELECT *
FROM orders
WHERE user_id = 100;
```

EXPLAIN 常见节点：

- Seq Scan：顺序扫描。
- Index Scan：通过索引访问数据。
- Index Only Scan：尽可能只通过索引获取数据。
- Bitmap Index Scan：构建位图索引扫描结果。
- Bitmap Heap Scan：根据位图访问数据页。
- Nested Loop：嵌套循环连接。
- Hash Join：哈希连接。
- Merge Join：归并连接。
- Sort：排序操作。
- Aggregate：聚合操作。

重点关注：

1. estimated rows：优化器估算的行数。
2. actual rows：实际返回的行数。
3. loops：节点执行次数。
4. actual time：实际执行耗时。
5. Buffers：数据页访问情况。
6. 是否存在大量排序、磁盘临时文件和重复扫描。

例如，Nested Loop 对小结果集通常很好，但当外层记录很多且内层缺少索引时，成本可能很高。

`EXPLAIN ANALYZE` 会真正执行 SQL。对 UPDATE、DELETE 等语句进行分析时，需要考虑实际数据修改风险。

## 四、事务隔离级别与 MVCC

PostgreSQL 通过 MVCC 实现并发控制。更新数据时，通常会产生新的行版本，而不是简单覆盖原有版本。

MVCC 的优势：

- 读操作通常不会阻塞写操作。
- 写操作通常不会阻塞普通快照读。
- 提高并发访问能力。
- 支持一致性快照。

SQL 标准定义的隔离级别：

| 隔离级别 | 主要特征 |
|---|---|
| READ UNCOMMITTED | 允许最低级别隔离，SQL 标准允许脏读 |
| READ COMMITTED | 每条语句读取已提交数据 |
| REPEATABLE READ | 事务内读取使用稳定快照 |
| SERIALIZABLE | 提供可串行化执行保证 |

PostgreSQL 的 READ UNCOMMITTED 实际按 READ COMMITTED 处理。

在 PostgreSQL 中：

- READ COMMITTED 每条语句通常获得新的快照。
- REPEATABLE READ 在事务内使用稳定快照。
- SERIALIZABLE 通过额外并发控制检测不可串行化情况，必要时中止事务。

SERIALIZABLE 可能出现序列化失败，应用需要设计合理重试机制。

## 五、数据库锁

常见锁类型：

**1. 行锁**

通过 `SELECT FOR UPDATE` 锁定查询到的行。

```sql
BEGIN;

SELECT *
FROM accounts
WHERE id = 100
FOR UPDATE;

UPDATE accounts
SET balance = balance - 100
WHERE id = 100;

COMMIT;
```

适合账户余额修改、库存扣减等需要串行化特定记录更新的场景。

**2. 表锁**

用于控制表级访问，不同锁模式之间具有不同的兼容关系。

**3. advisory lock**

PostgreSQL 提供应用可控的咨询锁，用于协调业务任务。数据库不会自动理解其对应的业务资源。

常见锁问题：

- 死锁：事务之间循环等待。
- 长事务：长期持有锁，阻碍其他事务。
- 锁竞争：大量事务同时访问热点记录。
- 锁升级和锁粒度误解：PostgreSQL 不应简单套用其他数据库的锁升级机制。

减少死锁的方式包括统一资源访问顺序、缩短事务时间、合理设计索引和减少事务内外部调用。

可以通过 `pg_stat_activity`、`pg_locks` 等视图排查锁等待。

## 六、索引类型与适用场景

PostgreSQL 支持多种索引类型。

| 类型 | 特点 | 适用场景 |
|---|---|---|
| B-Tree | 默认索引，支持等值和范围查询 | ID、时间、排序 |
| Hash | 哈希索引，主要支持等值比较 | 特定等值检索 |
| GIN | 倒排索引 | JSONB、数组、全文检索 |
| GiST | 通用搜索树 | 空间数据、范围及相似性检索 |
| SP-GiST | 空间分区搜索树 | 特定非平衡数据结构 |
| BRIN | 块范围摘要索引 | 大型、物理顺序相关表 |

普通 B-Tree 示例：

```sql
CREATE INDEX idx_orders_user_id
ON orders(user_id);
```

联合索引：

```sql
CREATE INDEX idx_orders_user_status_time
ON orders(user_id, status, created_at DESC);
```

联合索引通常需要考虑最左侧列的使用情况，但 PostgreSQL 也可能通过位图扫描、跳跃扫描相关优化能力和其他执行策略利用索引，不能简单认为缺少首列就一定完全无法使用。

索引失效或利用率降低的常见情况：

1. 对索引字段使用不匹配的函数表达式。
2. 隐式类型转换导致表达式不匹配。
3. 使用前置通配符的 LIKE。
4. 查询条件选择性太低。
5. 表数据量很小，顺序扫描成本更低。
6. 统计信息过期，导致优化器估算不准确。
7. 联合索引字段顺序不符合查询特点。

表达式索引可以优化特定函数查询：

```sql
CREATE INDEX idx_users_lower_email
ON users (LOWER(email));
```

对应查询：

```sql
SELECT *
FROM users
WHERE LOWER(email) = LOWER('A@EXAMPLE.COM');
```

部分索引可以只索引满足条件的数据：

```sql
CREATE INDEX idx_orders_pending
ON orders(created_at)
WHERE status = 'PENDING';
```

索引不是越多越好。索引会增加写入成本、存储空间和维护开销。

## 七、pgvector 与向量检索

pgvector 是 PostgreSQL 的向量扩展，用于保存向量并执行相似度搜索。

典型应用包括：

- 语义搜索。
- RAG 知识库检索。
- 商品相似推荐。
- 文档相似度匹配。
- 图像特征检索。

创建扩展：

```sql
CREATE EXTENSION IF NOT EXISTS vector;
```

创建向量字段：

```sql
CREATE TABLE documents (
    id BIGSERIAL PRIMARY KEY,
    content TEXT,
    embedding VECTOR(1536)
);
```

其中 1536 表示向量维度，实际应与使用的嵌入模型输出维度一致。

插入数据：

```sql
INSERT INTO documents(content, embedding)
VALUES (
    'PostgreSQL 向量检索',
    '[0.1, 0.2, 0.3]'
);
```

示例向量维度仅用于说明，实际插入时必须与字段定义一致。

常见距离操作符：

| 操作符 | 含义 |
|---|---|
| `<->` | L2 欧氏距离 |
| `<#>` | 负内积 |
| `<=>` | 余弦距离 |

相似度检索：

```sql
SELECT
    id,
    content,
    embedding <=> '[0.1,0.2,0.3]'::vector
        AS distance
FROM documents
ORDER BY distance
LIMIT 10;
```

余弦距离越小，通常表示方向越相似。若需要余弦相似度，可以在归一化定义一致的情况下通过 `1 - distance` 计算。

向量索引常见类型：

- HNSW：图结构近似最近邻索引，通常具有较好的查询性能，但构建和存储成本较高。
- IVFFlat：基于聚类分区的近似最近邻索引，需要合理设置分区数量和探测参数。

示例：

```sql
CREATE INDEX idx_documents_embedding
ON documents
USING hnsw (embedding vector_cosine_ops);
```

向量检索需要权衡召回率、延迟、内存和索引构建成本。近似最近邻并不保证一定返回数学意义上的精确最近邻。

实际 RAG 系统还需要结合业务过滤、文本切分、元数据管理和检索结果重排。

## 八、慢查询排查

慢查询排查建议按照以下流程：

1. 获取慢 SQL 和参数。
2. 确认执行频率与平均耗时。
3. 查看 `EXPLAIN ANALYZE`。
4. 判断是顺序扫描、索引扫描还是连接成本过高。
5. 检查索引设计和字段选择性。
6. 检查统计信息与表膨胀情况。
7. 检查锁等待和事务时间。
8. 修改 SQL 或索引后进行对比验证。

PostgreSQL 常用监控视图：

```sql
SELECT
    pid,
    usename,
    state,
    wait_event_type,
    wait_event,
    query
FROM pg_stat_activity;
```

查询数据库索引统计：

```sql
SELECT
    relname,
    indexrelname,
    idx_scan,
    idx_tup_read,
    idx_tup_fetch
FROM pg_stat_user_indexes;
```

`pg_stat_statements` 扩展可以用于统计 SQL 执行次数、总耗时和平均耗时等信息。

还要关注：

- autovacuum 是否正常运行。
- 是否存在长期未提交事务。
- 是否出现大量临时文件。
- 是否存在连接池耗尽。
- 是否出现频繁的磁盘读写。

## 九、面试高频追问

**1. PostgreSQL 为什么使用 MVCC？**

通过多版本数据降低读写之间的阻塞，提高并发能力。

**2. READ COMMITTED 和 REPEATABLE READ 有什么区别？**

前者每条语句通常读取新的已提交快照，后者在事务内维持稳定快照。

**3. 为什么索引越多不一定越好？**

索引会增加 INSERT、UPDATE、DELETE 的维护成本，同时占用磁盘和缓存空间。

**4. EXPLAIN ANALYZE 有什么风险？**

它会真实执行查询，修改语句可能改变数据，不能将其视为纯粹的计划查看命令。

**5. GIN 和 B-Tree 有什么区别？**

B-Tree 主要用于常规排序和范围查询，GIN 更适合包含关系、数组、JSONB 和全文检索等场景。

**6. pgvector 为什么使用近似最近邻索引？**

高维向量精确检索成本较高，近似算法能够在召回率和查询性能之间取得平衡。

---

