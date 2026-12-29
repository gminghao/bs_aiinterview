# 登阶 · AI 模拟面试

上传简历 → AI 按你的经历出题面试 → 技术点和错题沉淀复盘。

一个可长期使用的 AI 模拟面试平台：简历、面试记录、报告都保存在服务端，换设备也能接着练。

## 功能

**用户端**
- 多简历管理：一份简历一个卡片，快速切换，上传自动设为当前；面试和题库用当前简历
- 简历解析与评价：PDF / Markdown / TXT / 图片（OCR），原文件预览下载；规则完整度 70% + AI 表达 30% 分开评分，亮点与建议带原文依据，常规检查
- 简历在线编辑：转 Markdown 编辑、AI 改写、保存重新评分、导出
- 轮询制模拟面试：技术面 → HR 面 → 压力面接力，每轮 3 问，共用一份记录；也可单选一种面试官；语音转文字作答，追问贴合回答
- 面试报告：结束生成评分、优点、不足与改进建议；历史记录可回看
- 复盘：技术点、统计、错题本，面试后自动沉淀
- 各页状态栏展示真实积累（简历分、最近面试、技术点掌握、错题），面试页有分数走势折线图

**管理端**
- 数据统计、用户列表、知识文档查看、面试官提示词配置（下一场生效）
- 普通用户不可见、不可访问

明确不做：岗位 JD、HR 端、改版简历生成、雷达图。

## 技术栈

- 后端：Java 21、Spring Boot 3、Spring AI Alibaba（通义千问）、MyBatis-Plus
- 数据库：PostgreSQL + pgvector（RAG 向量检索，13 篇知识文档，chunk 400 / overlap 100，top-k 3，阈值 0.65）
- 缓存与限流：Redis + Redisson
- 前端：Vue 3 + TypeScript + Vite + Element Plus + Pinia，暖纸工具 UI
- 部署：Docker Compose + Nginx，2 核 2G VPS 可运行

## 快速开始

1. 复制 `.env.example` 为 `.env`，填入数据库密码、JWT 密钥与通义千问 `SPRING_AI_DASHSCOPE_API_KEY`
2. 启动后端与依赖：`docker compose up -d --build`
3. 前端构建后由 Nginx 托管，`/api` 反代到后端 8123 端口（SSE 关闭缓冲）

数据库表结构见 `db/migration/`，接口文档见 Apifox 项目「登阶」，测试与验收见 `docs/测试与验收报告.md`，待办见 `docs/待办清单.md`。

## 分支

- `main`：原始项目，保留供复刻学习
- `feat/bishe-version`：毕业设计最新版
