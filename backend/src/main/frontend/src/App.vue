<script setup lang="ts">
import { computed, ref, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import { useUserStore } from "./stores/user";
import { useFarmStore } from "./stores/farm";
import { http } from "./api/client";
import Icon from "./components/Icon.vue";
const route = useRoute(),
  router = useRouter(),
  user = useUserStore(),
  farm = useFarmStore();
const menuOpen = ref(false),
  logoutError = ref("");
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
      <router-link to="/" class="brand"
        ><span class="brand-symbol"><Icon name="leaf" :size="27" /></span
        ><span>种界<small>ZHONGJIE</small></span></router-link
      >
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
        <div v-if="farm.loading" class="page-loading" role="status">
          正在加载…
        </div>
        <div v-show="!farm.loading">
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
  margin-top: 60px;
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
}
.main-content {
  padding-top: 20px;
}
@media (max-width: 700px) {
  .main-nav {
    margin-top: 30px;
  }
  .main-content {
    padding: 12px;
  }
}
</style>
