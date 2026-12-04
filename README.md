# 种界 · AI 农事助手

种界是一个面向农户的 Web 应用，当前聚焦番茄、小麦和玉米。用户可以从三维农田选择地块，上传照片并描述现场情况。助手结合田块资料、近期农事记录和农技知识，给出观察建议。用户记录现场变化后，可以继续复查。

## 评审体验

- 在线演示：[种界 · AI 农事助手](https://www.zhongjiefarm.com/ai/index.html)
- 代码仓库：[zhongjiefarm](https://github.com/mortonmiao62-boop/zhongjiefarm)
- 农户体验账号与密码见参赛材料中的评审体验说明。

登录后，在「我的农田」点选地块，从右侧进入「农事助手」。可在历史对话中打开已有案例，查看图文分析、工具步骤、检索记录和追问。也可以选择休耕地，比较候选作物并切换三维预览。实际播种后，再在系统中登记播种日期。

## 技术架构

前端使用 Vue 3、TypeScript、Pinia、Vite 和 Three.js。后端使用 Java 8、Spring Boot 2.7、MyBatis 和 MySQL，负责身份校验、业务数据读写和 Agent 工具执行。模型通过 Function Calling 请求工具，后端校验参数和资源归属后执行。前端通过 SSE 接收任务快照，连接中断时可轮询任务状态。农技资料通过百炼检索，建议可展开查看引用和适用条件。

农户端用 Vue 3、TypeScript、Pinia 和 Three.js。后端用 Java 8、Spring Boot 2.7 和 MySQL。模型与知识库检索分别配置，环境变量见 [配置模板](backend/.env.example)。

## 本地启动

准备 JDK 8、Maven、MySQL 和 Node.js 22。新建数据库使用 [初始化脚本](backend/sql/init.sql)。已有数据库先备份，再根据表结构执行 [升级脚本](backend/sql/upgrade.sql)。

按 [环境变量模板](backend/.env.example) 设置后端进程的环境变量。默认连接本机 MySQL 的 `zhongjie_farm` 库，数据库密码使用 `DB_PASSWORD`。文本和视觉模型的接入参数以及百炼知识检索参数分别配置。也可以在后端工作目录使用被 Git 忽略的 `application-private.yml`。Spring Boot 默认不会自动读取普通 `.env` 文件。

在项目根目录打开终端启动后端。

```sh
cd backend
mvn spring-boot:run
```

另开一个终端，从项目根目录启动前端。

```sh
cd backend/src/main/frontend
npm ci
npm run dev -- --host 127.0.0.1
```

打开 Vite 输出的 `/ai/` 地址。开发环境的 API 请求由 Vite 转发到本地 8088 端口。

## 构建与部署

先在 `backend/src/main/frontend` 执行 `npm ci` 和 `npm run build`。再到 `backend` 目录打包并启动。

```sh
mvn package
java -jar target/zhongjie-farm-1.0.0.jar
```

本地部署入口为 `http://localhost:8088/ai/index.html`。部署迁移时一并备份数据库和已配置的私有复查照片目录。

## 数据与检查

农田的 3D 场景用于示意，环境数据以页面标注的来源为准。农事记录保存在后端数据库，助手在分析时参考当前茬次的近期记录。

前端用 `npm run typecheck` 检查类型，后端用 `mvn test` 运行测试。[Agent 评测题](backend/doc/evaluation/cases.json)和[现场复查场景](backend/doc/evaluation/review-cases-v3.json)用于记录评测问题与预期行为。

## 团队信息

- 学校：潍坊理工学院
- 队伍名称：待填写
- 队长与成员分工：待填写
- 指导教师：待填写
