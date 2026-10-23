# 种界 · 可视化农事 Agent

面向 AI Web 开发挑战赛的农事助手：番茄异常观察、资料检索、人工巡查草案，以及休耕地种植规划与 3D 预览。小程序源码保留在 miniprogram/，本轮更新聚焦 Web。

## 技术与功能

- Vue 3、TypeScript、Pinia、Three.js；Spring Boot 2.7、Java 8、MySQL。
- 文本与图片：DeepSeek Flash；工具调用由后端校验，带任务预算、取消、历史与账号隔离。
- RAG：百炼北京知识检索服务；展示云端片段来源，失败时明确使用本地番茄资料兜底。
- 种植候选卡片联动 3D；保存规划不等于实际种植。巡查工单须由用户确认。
- 环境数据可能含模拟记录，三维场景为示意，不代表真实地理或生长预测。

## 本地运行

1. 安装 JDK 8、Maven、Node.js 与 MySQL；按 backend/sql/init.sql 初始化数据库，并根据已有库状态检查迁移脚本（不要对现有数据库重复执行初始化）。
2. 在 IDEA FarmRunner 运行环境设置 DB_PASSWORD、DEEPSEEK_API_KEY、BAILIAN_API_KEY，其他配置参见 backend/.env.example。普通 .env 不会被 Spring 自动加载。
3. 运行后端，工作目录设为 backend：

```sh
cd backend
mvn spring-boot:run
```

4. 开发前端，在另一个终端运行：

```sh
cd backend/src/main/frontend
npm ci
npm run dev -- --host 127.0.0.1
```

访问 Vite 打印的 /ai/ 地址，开发 API 代理指向 localhost:8088。

后端可选读取工作目录中的 application-private.yml；此文件只用于本机，已被 Git 忽略。公开源码不包含真实 API 密钥。百炼与 DeepSeek 的密钥来自不同平台，不能互换。

## 第二版交互

结构化追问与关联修订、3D 候选方案比较、引用原文定位、检索记录、真实模型 SSE 与轮询降级。参见 [第二版使用说明](backend/doc/Agent第二版使用说明.md)。40 个评测案例与运行脚本位于 backend/doc/evaluation/ 和 backend/scripts/；农技结论需人工复核。

## 检查与打包

```sh
# backend/src/main/frontend
npm run typecheck
npm run build
# backend
mvn test
mvn package
```

前端构建写入 backend/src/main/resources/static/ai。打包后在 backend 目录执行 java -jar target/zhongjie-farm-1.0.0.jar，访问 http://localhost:8088/ai/index.html。
浏览器回归脚本位于 backend/src/main/frontend/scripts，认证与 AI 使用显式模拟接口；不代表真实农业诊断验证。真实模型测试为可选项。

## 文档与资料

- [模型与检索配置](backend/doc/百炼检索与DeepSeek配置说明.md)
- [种植规划与 3D 联动](backend/doc/Agent种植规划与3D联动说明.md)
- [前端说明](backend/src/main/frontend/README.md)
- [番茄知识资料](backend/doc/knowledge/tomato-v2/README.md)

依赖、编译产物、本机上传文件、备份和私有配置不纳入后续提交；原有 Git 历史保留。参赛团队与指导教师信息请在正式提交材料中补充。
