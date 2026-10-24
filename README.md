# 种界 · 农事助手

帮助农户观察作物、记录农事与规划种植的 Web Agent。支持照片线索分析、资料检索、农户自用观察清单、现场反馈复核，以及种植候选的 3D 比较。

## 技术栈

Vue 3 / TypeScript / Pinia / Three.js；Spring Boot 2.7 / Java 8 / MySQL。文本和图片模型使用 DeepSeek，知识检索使用百炼。模型工具由服务端进行归属、参数与证据校验。

## 本地开发

安装 JDK 8、Maven、Node.js 与 MySQL。新数据库使用 backend/sql/init.sql 初始化；已有数据库按需检查迁移脚本，不重复初始化。

在后端运行环境配置 DB_PASSWORD、DEEPSEEK_API_KEY、BAILIAN_API_KEY；其他配置见 [环境变量模板](backend/.env.example)。普通 .env 文件不会被 Spring 自动加载。开发机可使用已被 Git 忽略的 backend/application-private.yml，后端工作目录设为 backend。

```sh
# 后端
cd backend
mvn spring-boot:run
```

```sh
# 另一终端：前端开发
cd backend/src/main/frontend
npm ci
npm run dev -- --host 127.0.0.1
```

访问 Vite 打印的 /ai/ 地址，API 代理指向 localhost:8088。

## 检查和打包

前端构建产物不提交 Git。打包后端前必须先构建前端：

```sh
cd backend/src/main/frontend
npm ci
npm run typecheck
npm run build
```

```sh
cd backend
mvn test
mvn package
java -jar target/zhongjie-farm-1.0.0.jar
```

访问 http://localhost:8088/ai/index.html。浏览器回归脚本位于前端 scripts/，通过 test:ui、test:farm、test:planting、test:v2、test:v3 执行；需本机 Playwright 与 Edge。这些检查使用显式接口样本，不代表农技准确率。真实模型检查需显式启用 AGENT_LIVE_SMOKE，并产生 API 用量。

## 文档与数据

- [使用与部署说明](docs/usage.md)
- [前端开发](backend/src/main/frontend/README.md)
- [知识资料来源与维护](backend/doc/knowledge/tomato-v2/README.md)
- [评测案例](backend/doc/evaluation/cases.json)
- [现场复核场景](backend/doc/evaluation/review-cases-v3.json)

三维场景为示意，环境记录可能包含模拟数据。保存规划不等于实际种植，复核建议不是确诊；巡查工单需用户确认。现场补拍照片受保护存储，部署迁移需同时备份任务数据库与私有照片目录。

仓库保留源码、测试、SQL、配置模板、必要文档与知识来源；依赖、构建产物、私有配置、上传文件、本地检查报告与截图不纳入后续提交。小程序位于 miniprogram/。参赛团队与指导教师信息见正式参赛材料。
