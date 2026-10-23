# 种界 · AI 农事助手 Web V1

基于 Vue 3 + TypeScript + Pinia 的农事 Agent 工作台。第一版聚焦农田概览、农事助手、作物诊室三个页面。小程序目录不在本次修改范围内。

## 本地运行

```sh
npm ci
npm run dev -- --host 127.0.0.1
```

打开终端打印的 `/ai/` 地址（默认 http://127.0.0.1:5173/ai/）。后端未运行时可以浏览明确标注的示例空间、切换田块和图表、预览上传照片。真实登录、模型对话和照片分析需要 Java 服务运行在 `http://localhost:8088`，并配置数据库和 AI 服务。新版 Agent 详见 `backend/doc/Agent种植规划与3D联动说明.md`。

开发代理在 `vite.config.ts` 中配置。API 密钥继续由后端管理，前端不包含模型密钥。登录沿用原有手机号、密码和 Session Cookie。

```sh
npm run typecheck
npm run build
```

构建结果写入 `../resources/static/ai`，由 Spring 同源提供。Java 门户控制器中的 `/`、`/home`、`/ai` 和 `/ai/` 均跳转 `/ai/index.html`（Spring 默认不会自动提供子目录首页）。需要重新编译/启动 Java 应用才能让新入口生效。后端直接访问地址是 http://localhost:8088/ai/index.html 。旧门户文件保留，新版导航不再展示认养、活动等次要功能。

## 第一版已实现

- 农田概览：可键盘操作的示意田块图、地块切换、温度/空气湿度趋势、当前地块详情、预警数量。
- 农事助手：地块上下文、照片联合分析、真实工具进度、农技证据、可编辑巡查草案、用户确认后下单、工单状态刷新、服务端任务历史。
- 作物诊室：拖放/选择/粘贴图片、格式与大小校验、压缩预览、图片分析接口、结果显示；登录时保留照片。
- 统一登录弹窗、移动端导航、减少动态效果偏好、Markdown 安全清洗、按路由分包。

真实接口：`/wxapi/farmer/me`、`/wxapi/farmer/login`、`/wxapi/plot/my/{id}`、`/web/crop/all`、`/wxapi/warn/my/{id}`、`/wxapi/sim/trend/{id}`、`/web/ai/runs` 及其任务子接口、`/web/ai/diagnose`。

## 数据与功能边界

种植规划入口：选择示意空地或真实休耕地 → 填写条件 → Agent 返回有依据、条件和风险的候选卡片 → 3D 预览 → 返回卡片确认保存。规划保存在任务记录中，不会改变地块种植状态。`npm run test:planting` 验证此流程，详情见 `backend/doc/Agent种植规划与3D联动说明.md`。文本与图片模型使用 DeepSeek Flash，番茄农技检索已接入百炼云端服务。

- Three.js 农场不代表真实地理边界；每组展示最多 5 块账号地块和 1 块示意预留地，支持翻组、地块列表和下拉菜单选择。
- 拖动旋转、滚轮缩放、右键平移；选择地块平滑靠近，支持俯视、返回全景、大视野和暂停动效。WebGL 不可用时可使用平面列表。
- 预留地可预览番茄、小麦、玉米外观；预览不会写入数据库，也不代表 Agent 已验证适种性。助手入口会明确预留地尚未绑定真实地块。
- 图表支持悬停与滑杆查看历史，温度用橙色、空气湿度用蓝色；动画不代表实时采集。
- 游客环境数据为固定示例，未登录不调用模型或执行任务。
- 登录后的环境记录来自现有气象模块，可能包含模拟数据。空气湿度不等于土壤水分。
- Agent 读取真实模型流式内容，通过 SSE 推送任务快照和工具进度；连接异常时回退到每 1.2 秒轮询。生成中的文字标明尚未经完整核对。新增结构化追问、修订差异、引用定位和 3D 同地块候选比较；详见第二版使用说明。
- 知识检索优先使用百炼云端番茄资料，失败时回退 4 条本地资料摘要并标注来源。人工巡查工单必须经过后端确认事务。模型不能直接执行写入工具。

## 浏览器检查

`scripts/verify-agent.cjs` 使用 Playwright 和本机 Edge，无界面执行当前版检查。旧 `verify-ui.cjs` 保留为前一版参考，不再由 `test:ui` 调用。需安装 Playwright，或把 `PLAYWRIGHT_MODULE` 指向现有 Playwright 模块。`PREVIEW_URL` 可覆盖默认预览地址。

```sh
npm run test:ui
```

检查概览可用、上传校验、照片带入助手、登录保留照片、任务参数、实时状态、证据链接、HTML 清洗、确认前不下单、编辑备注、工单刷新、历史恢复、手机布局和失败保留问题。认证与 AI 流程使用显式 mock 接口，不代表生产模型验证。截图与检查结果保存在 `backend/doc/ui-review/`。

## 设计方向与参考

视觉主题为「晴日农场」：暖白界面、深绿操作、浅蓝天空、青蓝水渠、金色麦田和橙红果实。三维场景按需加载，作物使用实例化绘制；离屏、切换页面或后台时暂停渲染，销毁时释放 GPU 资源。`npm run test:farm` 检查场景、规划预览、图表与降级入口；`npm run test:ui` 检查 Agent 流程。

- [Linear — A calmer interface for a product in motion（2026）](https://linear.app/now/behind-the-latest-design-refresh)：参考稳定的导航、操作位置与清楚的界面层级。
- [Vercel Geist — Typography](https://vercel.com/geist/typography)：参考标题、正文和辅助信息的类型层级。
- [Vercel Geist — Grid](https://vercel.com/geist/grid)：参考明确的网格与内容分区。

以上为布局原则参考，种界的配色、文案、组件与农田示意图为本项目实现。
