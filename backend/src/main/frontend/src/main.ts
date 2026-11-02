import { createApp } from "vue";
import { createPinia } from "pinia";
import App from "./App.vue";
import router from "./router";
import "./assets/main.css";
import "./assets/sunnyTheme.css";
import "./assets/workspaceTheme.css";
import "./assets/fieldStudio.css";
import "./assets/agentStudio.css";

createApp(App).use(createPinia()).use(router).mount("#app");
