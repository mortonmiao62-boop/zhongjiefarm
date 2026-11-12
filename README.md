# 种界 · 农事助手

种界是一个面向农户的 Web 应用。登记田块后，可以记录农事、上传作物照片向助手提问，也可以比较休耕地的种植方案。规划保存后，由农户在实际播种时确认日期。结束本茬后，田块恢复休耕，记录留在历史里。

农户端用 Vue 3、TypeScript、Pinia 和 Three.js。后端用 Java 8、Spring Boot 2.7 和 MySQL。模型与知识库检索分别配置，环境变量见 [配置模板](backend/.env.example)。
##
在线演示网址:（zhongjiefarm.com)
测试账号：
用户端：15805374457
        123456
管理端：admin
       admin123
##
## 本地启动

新建数据库时执行 `backend/sql/init.sql`。已有数据的环境按需执行迁移脚本。配置数据库密码和所需的模型密钥后，在项目根目录运行：

```sh
cd backend
mvn spring-boot:run
```

另开一个终端，从项目根目录运行：

```sh
cd backend/src/main/frontend
npm ci
npm run dev -- --host 127.0.0.1
```

打开 Vite 输出的 `/ai/` 地址。开发环境的 API 请求由 Vite 转发到本地 8088 端口。也可以在前端目录运行 `npm run build`，再由 Spring 提供页面。

## 数据与检查

农田的 3D 场景用于示意，环境数据以页面标注的来源为准。农事记录保存在后端数据库，助手在分析时参考当前茬次的近期记录。

前端用 `npm run typecheck` 检查类型，后端用 `mvn test` 运行测试。[Agent 评测题](backend/doc/evaluation/cases.json)和[现场复查场景](backend/doc/evaluation/review-cases-v3.json)用于记录评测问题与预期行为。
