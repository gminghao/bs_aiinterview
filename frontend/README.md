# AI 面试助手 · 前端（Vue 3）

毕设 `bs_aiinterview` 的前端，分支 `feat/lujie-style-frontend` 上新建的 `frontend/` 目录。
技术栈：Vite + Vue 3 + TypeScript + Element Plus + Pinia + Axios。
设计参考录阶 LuJie CareerKit（设计语言，不抄代码）：浅色中性底、细边框卡片、
控制中心仪表盘、步骤条、空状态带引导按钮。详见 `../files/录阶设计参考_毕设前端.md`
与规划 `../hidden_files/bs_lujie_plan.md`。

## 启动

```bash
npm install
npm run dev      # http://localhost:5173，/api 经 Vite 代理到 http://localhost:8123
npm run build    # 类型检查 + 生产构建
```

后端默认端口 8123、context-path `/api`；后端无 CORS 配置，开发期必须走 Vite 代理，
不要在代码里写死 `localhost`。

## 页面与接口

| 页面 | 路由 | 接口 |
|---|---|---|
| 登录 / 注册 | `/login`、`/register` | POST `/api/user/login`、`/register`（token 存 localStorage，`Authorization: Bearer`） |
| 控制中心 | `/` | GET `/api/resume/check`、`/api/interview-topics/list`、`/api/mistake-book/list` |
| 简历 | `/resume` | POST `/api/resume/create`（字段 `file`）、GET `/api/resume/check` |
| 模拟面试 | `/interview` | POST `/api/interview-chat/start`（无请求体）、`/continue`（只传 `userInput`），SSE 流式；题库 POST `/api/interview-chat/generate-pool`（字段 `resumeFile` + `questionCount`）、`/preload-pool`（裸 `QuestionPoolVO` 返回） |
| 题库 | `/topics` | GET `/api/interview-topics/list`、POST `/add`、DELETE `/clear` |
| 题库统计 | `/topics/stats` | GET `/api/interview-topics/stats` |
| 错题本 | `/mistakes` | GET `/api/mistake-book/list`（分页）、POST `/add`、DELETE `/delete`、POST `/add-answer` |

## 待核实（联调时消除，不要先写死）

- SSE 事件格式：当前按 `Flux<String>` 纯文本增量解析，容错处理了 `data:` 前缀与 `[DONE]`；
  结束标识、是否包 JSON 需一次真实调用确认。
- `/mistake-book/add-answer` 的 `userAnswer` 绑定方式：当前 body + query 双通道发送。
- `/mistake-book/delete` 的 DELETE 带 body 是否正常发出。
