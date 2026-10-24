# 种界 Web 前端

Vue 3、TypeScript、Pinia 与 Three.js。开发 API 代理指向 localhost:8088，前端基础路径为 /ai/。

```sh
npm ci
npm run dev -- --host 127.0.0.1
npm run typecheck
npm run build
```

构建写入 ../resources/static/ai，由 Spring 同源提供；构建产物不提交 Git。模型密钥只在后端配置。

## 功能

- 农田概览：3D 地块、环境趋势、任务时间线与休耕地规划预览。
- 农事助手：地块登记、农事记录填写、资料检索、结构化追问、引用定位与农户自用观察清单。人工协助为可选入口，不自动创建工单。
- 现场复核：观察记录、最多3张补拍、受保护的历史照片对照与原假设复核。
- 种植规划：条件输入、候选比较、同地块3D切换与规划保存。

模型内容和工具进度通过 SSE 更新，异常回退轮询。普通诊断照片仅保留本次推理；现场补拍压缩照片通过后端权限接口回看。三维与动画不代表真实生长或实时传感器数据。

点击田块打开桌面侧栏或手机底部抽屉。四个视图分别提供全场作物分布、当前地块环境指标与历史曲线、待关注地块及预警详情、休耕地与示意空地规划入口；切换视图会打开对应面板，预警和规划会定位相应田块。普通滚轮浏览页面，Ctrl + 滚轮缩放；进入漫游后可直接滚轮缩放及触屏双指缩放旋转，Esc 退出漫游。手机默认单指上下浏览，抽屉可展开、滚动和关闭。

## 回归检查

scripts/ 中提供 Playwright 脚本，使用本机 Edge：

Playwright 已作为固定版本开发依赖写入锁文件，`npm ci` 会安装测试包。Windows 默认使用已安装的 Edge；Linux/macOS 先执行 `npx playwright install chromium`（Linux 如缺系统库可执行 `npx playwright install --with-deps chromium`）。设置 `PREVIEW_URL` 为已启动的前端地址后再运行检查。可用 `PLAYWRIGHT_CHANNEL` 指定浏览器通道。

```sh
npm run test:ui
npm run test:farm
npm run test:planting
npm run test:v2
npm run test:v3
```

可通过 PLAYWRIGHT_MODULE 指定 Playwright 模块路径，PREVIEW_URL 指定前端地址。检查使用显式模拟接口，结果与截图仅保存在本地 backend/doc/ui-review/。

完整使用说明见仓库 docs/usage.md。

## 模型与检索验证

后端 `mvn test` 默认只跑隔离数据和显式模型样本，不读取真实账号或调用付费模型。设 `AGENT_LIVE_KNOWLEDGE=true` 后单独运行 `mvn -Dtest=LiveCloudKnowledgeTest test`，可检查当前百炼应用是否真正召回小麦和玉米资料。

设 `AGENT_LIVE_EVALUATION=true` 后单独运行 `mvn -Dtest=LiveAgronomyEvaluationTest test`，会对18个问题调用真实模型，分别取得无工具基线与带RAG/工具的结果，产生正常API用量。测试地块与任务使用隔离H2，不创建真实农事或工单。结果写入 `backend/target/multicrop-live-evaluation.json`，包含耗时、回答、证据、工具次数和待人工审核项；不自动计算农技准确率。
