<script setup lang="ts">
import { computed, ref, watch, onMounted, onBeforeUnmount } from "vue";
import { useRoute, useRouter } from "vue-router";
import { useUserStore } from "./stores/user";
import { useFarmStore } from "./stores/farm";
import { http } from "./api/client";
import Icon from "./components/Icon.vue";
import PageSkeleton from "./components/PageSkeleton.vue";
import ErrorToast from "./components/ErrorToast.vue";
import brandLogo from "./assets/brand/zhongjie-logo-optimized.png";
const route = useRoute(),
  router = useRouter(),
  user = useUserStore(),
  farm = useFarmStore();
const menuOpen = ref(false),
  logoutError = ref("");
const reminders = ref<
  { id: string; plotCode: string; plotId: number; dueAt: number }[]
>([]);
let noticeTimer: ReturnType<typeof setInterval> | undefined;
let noticeVersion = 0;
async function refreshNotices() {
  const version = ++noticeVersion,
    id = user.farmer?.farmerId;
  if (!id) {
    reminders.value = [];
    return;
  }
  void farm.refreshWarnings();
  void farm.refreshPlots();
  try {
    const rows = await http.get<typeof reminders.value>(
      "/web/ai/runs/due-reminders",
    );
    if (version === noticeVersion && user.farmer?.farmerId === id)
      reminders.value = rows || [];
  } catch {
    if (version === noticeVersion) reminders.value = [];
  }
}
watch(
  () => user.farmer?.farmerId,
  () => {
    reminders.value = [];
    void refreshNotices();
  },
);
onMounted(() => {
  window.addEventListener('focus',refreshNotices);
  void refreshNotices();
  noticeTimer = setInterval(() => {
    if (!document.hidden) void refreshNotices();
  }, 30000);
});
onBeforeUnmount(() => {
  window.removeEventListener('focus',refreshNotices);
  noticeVersion++;
  clearInterval(noticeTimer);
});
const initialLoading = computed(() => farm.loading && !farm.plots.length);
const links = [
  { path: "/", label: "我的农田", icon: "grid" },
  { path: "/assistant", label: "农事助手", icon: "spark" },
  { path: "/data", label: "农田数据", icon: "temp" },
  { path: "/fields", label: "农事记录", icon: "leaf" },
];
const title = computed(
  () => links.find((l) => l.path === route.path)?.label || "种界",
);
watch(
  () => user.farmer?.farmerId,
  (id) => {
    if (id) void farm.load();
  },
  { immediate: true },
);
watch(
  () => route.path,
  () => {
    menuOpen.value = false;
    document.title = ["/login", "/register"].includes(route.path)
      ? "种界 · AI 农事助手"
      : title.value + " · 种界 · AI 农事助手";
  },
  { immediate: true },
);
async function logout() {
  try {
    await http.post("/wxapi/farmer/logout");
    user.logout();
    await router.replace("/login");
  } catch {
    logoutError.value = "退出失败，请重试";
  }
}
</script>
<template>
  <router-view v-if="route.path === '/login' || route.path === '/register'" />
  <div v-else-if="user.farmer" class="workspace" :data-page="route.name">
    <button
      v-if="menuOpen"
      class="sidebar-scrim"
      aria-label="关闭导航"
      @click="menuOpen = false"
    ></button>
    <aside class="sidebar" :class="{ open: menuOpen }">
      <router-link to="/" class="brand" aria-label="种界首页"
        ><img
          :src="brandLogo"
          class="brand-logo"
          alt="种界 ZHONGJIE"
          width="160"
          height="64"
      /></router-link>
      <nav class="main-nav" aria-label="主要导航">
        <router-link
          v-for="link in links"
          :key="link.path"
          :to="link.path"
          :class="{ current: route.path === link.path }"
          :aria-current="route.path === link.path ? 'page' : undefined"
          ><Icon :name="link.icon" /><span>{{ link.label }}</span
          ><small
            v-if="link.path === '/data' && farm.pending.length"
            class="nav-count"
            :aria-label="farm.pending.length + '条天气提醒待复查'"
            >{{ farm.pending.length }}</small
          ><small
            v-if="link.path === '/assistant' && reminders.length"
            class="nav-count"
            :aria-label="reminders.length + '项复查到期'"
            >{{ reminders.length }}</small
          ></router-link
        >
      </nav>
      <details v-if="reminders.length" class="review-shortcut">
        <summary>{{ reminders.length }} 项复查到期</summary>
        <router-link
          v-for="reminder in reminders"
          :key="reminder.id"
          :to="{
            path: '/assistant',
            query: { run: reminder.id, plot: String(reminder.plotId) },
          }"
          >{{ reminder.plotCode }} · 去复查 →</router-link
        >
      </details>
      <div class="account-area">
        <p v-if="logoutError" class="error" role="alert">{{ logoutError }}</p>
        <button class="account" @click="logout">
          <span class="account-avatar"><Icon name="user" /></span
          ><span
            ><b>{{ user.farmer.farmerName }}</b
            ><small>退出登录</small></span
          >
        </button>
      </div>
    </aside>
    <div class="workspace-body">
      <header class="topbar">
        <div class="breadcrumb">
          <button
            class="icon-button mobile-menu"
            aria-label="打开导航"
            @click="menuOpen = !menuOpen"
          >
            <Icon name="menu" />
          </button>
        </div>
        <router-link to="/fields" class="fields-shortcut">记农事 ↗</router-link>
      </header>
      <main id="main-content" class="main-content">
        <PageSkeleton
          v-if="initialLoading"
          :kind="route.query.mode === 'planting' ? 'form' : String(route.name)"
        />
        <div v-show="!initialLoading">
          <router-view v-slot="{ Component }"
            ><KeepAlive
              ><component
                :is="Component"
                :key="String(route.name) + user.farmer.farmerId"
                @login="router.push('/login')" /></KeepAlive
          ></router-view>
        </div>
      </main>
    </div>
  </div>
  <ErrorToast />
</template>
<style scoped>
.nav-count {
  margin-left: auto;
  min-width: 20px;
  padding: 2px 5px;
  border-radius: 6px;
  background: #e4c784;
  color: #244f42;
  text-align: center;
  font-size: 11px;
}
.review-shortcut a {
  display: block;
  color: inherit;
  padding: 6px 0;
}
.review-shortcut summary {
  cursor: pointer;
}
.review-shortcut {
  margin: 12px 8px;
  color: #e9d49e;
  font-size: 12px;
  line-height: 1.7;
}
.topbar {
  display: none;
}
@media (max-width: 760px) {
  .topbar {
    display: flex;
  }
}
.main-nav {
  margin-top: 4px;
}
.account-area {
  margin-top: auto;
}
.fields-shortcut {
  color: #285849;
  font-weight: 600;
}
.sidebar {
  display: flex;
  flex-direction: column;
  padding: 24px 16px 16px;
}
.sidebar .brand {
  margin: 0 8px 26px;
}
.brand-logo {
  display: block;
  width: 160px;
  max-width: 100%;
  height: auto;
  filter: url("./assets/brand/dark-brand.svg#dark-brand");
}
.main-nav > a {
  min-height: 46px;
  gap: 12px;
  padding: 11px 14px;
}
.main-nav > a > svg {
  flex-shrink: 0;
}
.main-content {
  padding-top: 20px;
}
@media (max-width: 700px) {
  .main-nav {
    margin-top: 4px;
  }
  .main-content {
    padding: 12px;
  }
}
</style>
