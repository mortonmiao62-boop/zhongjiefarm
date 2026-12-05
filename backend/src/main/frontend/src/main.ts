import { createApp } from "vue";
import { createPinia } from "pinia";
import App from "./App.vue";
import router from "./router";
import "./assets/main.css";
import "./assets/sunnyTheme.css";
import "./assets/workspaceTheme.css";
import "./assets/fieldStudio.css";
import "./assets/agentStudio.css";
import { useAppErrors } from "./composables/useAppErrors";

const app = createApp(App);
const { pushError } = useAppErrors();

app.config.errorHandler = (error, _instance, info) => {
  console.error("[种界] 组件运行错误", error, info);
  pushError(error instanceof Error ? error.message : "页面渲染遇到问题，请刷新后重试");
};

window.addEventListener("unhandledrejection", (event) => {
  console.error("[种界] 未处理的异步错误", event.reason);
  const reason = event.reason;
  pushError(reason instanceof Error ? reason.message : "后台请求遇到问题，请稍后重试");
});

app.use(createPinia()).use(router).mount("#app");
