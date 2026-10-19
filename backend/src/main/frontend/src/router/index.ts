import { createRouter, createWebHashHistory } from "vue-router";
import Overview from "../views/Overview.vue";
export default createRouter({
  history: createWebHashHistory(),
  routes: [
    { path: "/", name: "overview", component: Overview },
    {
      path: "/assistant",
      name: "chat",
      component: () => import("../views/AgentChat.vue"),
    },
    {
      path: "/diagnose",
      name: "diagnose",
      component: () => import("../views/Diagnose.vue"),
    },
    { path: "/:pathMatch(.*)*", redirect: "/" },
  ],
  scrollBehavior() {
    return { top: 0 };
  },
});
