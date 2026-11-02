<script setup lang="ts">
import { computed, ref, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import { useUserStore } from "./stores/user";
import { useFarmStore } from "./stores/farm";
import { http } from "./api/client";
import Icon from "./components/Icon.vue";
import PageSkeleton from "./components/PageSkeleton.vue";
import brandLogo from "./assets/brand/zhongjie-logo.png";
const route = useRoute(),
  router = useRouter(),
  user = useUserStore(),
  farm = useFarmStore();
const menuOpen = ref(false),
  logoutError = ref("");
const initialLoading = computed(() => farm.loading && !farm.plots.length);
const links = [
  { path: "/", label: "我的农田", icon: "grid" },
  { path: "/assistant", label: "农事助手", icon: "spark" },
  { path: "/data", label: "农田数据", icon: "temp" },
  { path: "/fields", label: "农事记录", icon: "leaf" },
  { path: "/diagnose", label: "拍照问诊", icon: "camera" },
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
    document.title = title.value + " · 种界";
  },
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
          ><Icon :name="link.icon" /><span>{{ link.label }}</span></router-link
        >
      </nav>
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
            <Icon name="menu" /></button
          ><b>{{ title }}</b>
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
</template>
<style scoped>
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
  filter: brightness(0) invert(1);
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
