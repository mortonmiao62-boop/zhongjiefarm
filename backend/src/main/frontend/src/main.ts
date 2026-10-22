import { createApp } from "vue";
import { createPinia } from "pinia";
import App from "./App.vue";
import router from "./router";
import "./assets/main.css";
import "./assets/sunnyTheme.css";
import "./assets/workspaceTheme.css";

createApp(App).use(createPinia()).use(router).mount("#app");
