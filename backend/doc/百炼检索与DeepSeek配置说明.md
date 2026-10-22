# 当前模型与检索分工

- 文本 Agent：DeepSeek 官方 chat/completions，deepseek-flash。
- 图片识别：DeepSeek Flash，默认复用文本密钥。百炼只负责知识检索。
- 知识检索：北京空间 ws-mf8t7joejcoebaig，服务 aid-5a3927838feb4e328a727d03b298b5af，限定知识库 onh3ekge3o。
- 云端证据编号 RAG-，包含文档名、返回原文片段及可用的文档链接。失败回退本地 TOMATO- 资料并明确标注。成功但无命中时不伪造来源。
- 现有资料为番茄专题，其他作物不套用番茄文献。

## 配置

在 IDEA FarmRunner 运行环境中设置 DEEPSEEK_API_KEY 和 BAILIAN_API_KEY。前者来自 DeepSeek，后者来自百炼；两者不能互换。本机密钥已迁移至 Git 忽略的 backend/application-private.yml，运行工作目录需设为 backend。新环境请设置上述环境变量。
可选 AGENT_CHAT_MODEL / AGENT_VISION_MODEL、AGENT_CHAT_ENDPOINT / AGENT_VISION_ENDPOINT、DEEPSEEK_VISION_API_KEY、BAILIAN_SEARCH_API_KEY，详见 backend/.env.example。Spring Boot 不会自动加载普通 .env 文件，请在运行配置中设置环境变量。

修改后需重启 FarmRunner。旧任务保留原证据，需新建一次诊断或种植规划进行验证。

## 验证

真实百炼检索 HTTP 200 / success true / 5 条，限定知识库后再次验证成功。
DeepSeek 官方模型列表 HTTP 200，包含 deepseek-flash 与 deepseek-v4-pro。
使用程序生成的彩色矩形进行真实图片请求，HTTP 200，返回颜色答案；此测试不代表农作物诊断准确率。
本次修改前文件备份：.backups/cloud-rag-before-20261022/。
