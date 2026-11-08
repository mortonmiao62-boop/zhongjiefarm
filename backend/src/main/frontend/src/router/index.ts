import { createRouter, createWebHashHistory } from "vue-router";
import Overview from "../views/Overview.vue";
import { useUserStore } from "../stores/user";
const router = createRouter({
  history: createWebHashHistory(),
  routes: [
    {
      path: "/register",
      name: "register",
      component: () => import("../views/Login.vue"),
    },
    {
      path: "/login",
      name: "login",
      component: () => import("../views/Login.vue"),
    },
    {
      path: "/data",
      name: "data",
      component: () => import("../views/FarmData.vue"),
    },
    { path: "/", name: "overview", component: Overview },
    {
      path: "/fields",
      name: "fields",
      component: () => import("../views/MyFields.vue"),
    },
    {
      path: "/assistant",
      name: "chat",
      component: () => import("../views/AgentChat.vue"),
    },
    {
      path: "/diagnose",
      name: "diagnose",
      redirect: (to) => ({ path: "/assistant", query: { ...to.query, photo: "1" } }),
    },
    { path: "/:pathMatch(.*)*", redirect: "/" },
  ],
  scrollBehavior() {
    return { top: 0 };
  },
});
router.beforeEach(async (to) => {
  const user = useUserStore();
  if (!user.checked) await user.fetchMe();
  if (!user.farmer && !["/login", "/register"].includes(to.path))
    return { path: "/login", query: { redirect: to.fullPath } };
  if (user.farmer && ["/login", "/register"].includes(to.path)) return "/";
});
export default router;
