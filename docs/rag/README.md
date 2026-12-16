# RAG 知识文档说明

本目录只放**模板、清单与说明**，不放真实知识文档全文。

## 真实文档放哪里

- 位置：`src/main/resources/document/**/*.md`（本地）
- 加载器：`DocumentVectorStoreInitializer` 在应用启动时扫描 `classpath:document/**/*.md`，用 `MarkdownDocumentReader` 读取，先按标题切分，过长片段再用 `TokenTextSplitter` 二次切分，元数据含 `source=文件名`、`type=interview_knowledge`、`category=按文件名提取`、`load_time`。
- 切分配置（`application.yml` 为准）：`chunk-size=400`、`chunk-overlap=100`；检索 `top-k=3`、`similarity-threshold=0.65`；向量模型 `text-embedding-v3`、1024 维；向量库 pgvector、HNSW、`COSINE_DISTANCE`。
- **真实文档不进 Git**：`.gitignore` 忽略了 `src/main/resources/document/`，`git status` 看不到这些文件。答辩或演示时把文档放在本地 `document/` 目录下即可；打包后用 `jar tf target/*.jar | grep document/` 确认文档打进 JAR。

## 写作规范

- 每篇只用一个 `#` 标题；主要章节之间用一行 `---` 分隔（加载器按水平线切文档，不要滥用装饰线）。
- 代码块必须完整闭合；不写带出处的定论，不写任何真实凭据（密码、密钥、token）。
- 每篇 1800–3000 个汉字，讲概念、讲为什么、讲常见坑，给代码示例和面试追问作结。
- 模板见 `templates/interview-knowledge-template.md`。

## 文件名与 category 的坑（已按源码核实）

`category` 按文件名关键词、按固定顺序命中第一个即返回，顺序是：Java Core → Concurrency → Spring → Database → Redis → Network → Algorithm → System Design → DevOps → General。

因此文件名必须避坑，例如：

- 文件名含 `java` 一律进 Java Core：并发篇不能叫 `java-concurrency.md`，要用 `03-threads-locks.md`；系统设计篇不能叫 `11-java-web-system-design.md`，要用 `11-web-system-design.md`。
- 文件名含 `transaction` 会先命中 Spring（Spring 在 Database 之前）：MyBatis 篇不能叫 `07-mybatis-plus-transactions.md`，要用 `07-mybatis-plus-persistence.md`。
- 第 13 篇 `13-spring-ai-rag.md` 含 `spring`，命中 Spring，没有单独的 AI 分类，这是预期的。

完整清单见 `document-index.md`。

## 加载与重载

- 启动配置：`rag.document.auto-load=true`、`force-reload=false`、`ai-keywords=false`。
- 首次验证先只放 1 篇文档；如需强制重载，临时把 `force-reload` 改 `true`，测完**恢复 `false`**。强制重载是否清空已有向量待核实，只在开发库上试，不要在演示库上试。
- 启动日志应显示：扫描到 md 文件、切分、向量写入成功、无维度错误（维度须为 1024）。

## 检索验证

- **没有独立的 RAG 检索接口**，不要编造 `/rag/search` 之类接口。
- 验证方法：用 `POST /api/interview-chat/start` + `continue` 问文档内主题，对比有文档与无文档时的回答差异，至少做 1 次对照。
