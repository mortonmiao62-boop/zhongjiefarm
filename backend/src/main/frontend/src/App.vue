<script setup lang="ts">
import { computed, nextTick, onMounted, ref, watch } from "vue";
import { useRoute } from "vue-router";
import { useUserStore } from "./stores/user";
import { useFarmStore } from "./stores/farm";
import Icon from "./components/Icon.vue";
import LoginForm from "./components/LoginForm.vue";
const user = useUserStore(),
  farm = useFarmStore(),
  route = useRoute();
const menuOpen = ref(false),
  loginDialog = ref<HTMLDialogElement | null>(null);
const title = computed(() =>
  route.path === "/assistant"
    ? "农事助手"
    : route.path === "/diagnose"
      ? "作物诊室"
      : "农田概览",
);
const date = new Intl.DateTimeFormat("zh-CN", {
  month: "long",
  day: "numeric",
  weekday: "long",
  timeZone: "Asia/Shanghai",
}).format(new Date());
function openLogin() {
  loginDialog.value?.showModal();
  nextTick(() => loginDialog.value?.querySelector("input")?.focus());
}
watch(
  () => user.farmer,
  async () => {
    loginDialog.value?.close();
    if (user.checked) await farm.load();
  },
);
watch(
  () => route.path,
  () => {
    menuOpen.value = false;
    document.title = `${title.value} · 种界 Zhongjie`;
  },
);
onMounted(async () => {
  await user.fetchMe();
  if (!user.farmer) await farm.load();
});
</script>
<template>
  <div class="workspace" :data-page="route.name">
    <button
      v-if="menuOpen"
      class="sidebar-scrim"
      aria-label="关闭导航"
      @click="menuOpen = false"
    ></button>
    <aside class="sidebar" :class="{ open: menuOpen }">
      <router-link to="/" class="brand"
        ><span class="brand-symbol"><Icon name="leaf" :size="27" /></span
        ><span>种界<small>ZHONGJIE</small></span
        ><span class="brand-period">®</span></router-link
      >
      <div class="workspace-label">
        <span class="mini-dot"></span> 我的农事空间 <span>01</span>
      </div>
      <div class="nav-label">工作台 <span>WORKSPACE</span></div>
      <nav class="main-nav" aria-label="主要导航">
        <router-link to="/" :class="{ current: route.path === '/' }"
          ><Icon name="grid" /><span>农田概览</span
          ><span class="nav-end">01</span></router-link
        >
        <router-link
          to="/assistant"
          :class="{ current: route.path === '/assistant' }"
          ><Icon name="spark" /><span>农事助手</span
          ><span class="nav-end ai-tag">AI</span></router-link
        >
        <router-link
          to="/diagnose"
          :class="{ current: route.path === '/diagnose' }"
          ><Icon name="camera" /><span>作物诊室</span
          ><span class="nav-end">03</span></router-link
        >
      </nav>
      <div class="sidebar-note">
        <div class="note-sun"><Icon name="sun" :size="29" /></div>
        <span class="eyebrow">GROW WITH CARE</span>
        <p>耕耘有时，<br />生长有迹。</p>
        <span>让每一个农事决定，<br />更靠近土地的需要。</span>
        <div class="note-lines"></div>
      </div>
      <button class="account" @click="openLogin">
        <span class="account-avatar"><Icon name="user" :size="19" /></span
        ><span
          ><b>{{ user.farmer?.farmerName || "来种界，看看你的田" }}</b
          ><small>{{
            user.farmer ? "切换账号" : "登录以连接个人农田"
          }}</small></span
        ><Icon name="chevron" :size="15" />
      </button>
      <div class="sidebar-footer">种界 · AI 农事助手 <span>V.01</span></div>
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
          ><span>工作台</span><span class="breadcrumb-slash">/</span
          ><b>{{ title }}</b>
        </div>
        <div class="topbar-right">
          <span class="top-date">{{ date }}</span
          ><span class="mode-pill"
            ><span class="mini-dot"></span
            >{{ farm.demo ? "示例空间" : "个人空间" }}</span
          >
        </div>
      </header>
      <main id="main-content" class="main-content">
        <div
          v-if="!user.checked || farm.loading"
          class="page-loading"
          role="status"
        >
          <span class="loading-orbit"></span>正在整理农田信息…
        </div>
        <div v-if="user.checked" v-show="!farm.loading">
          <router-view v-slot="{ Component }"
            ><KeepAlive
              ><component :is="Component" @login="openLogin" /></KeepAlive
          ></router-view>
        </div>
      </main>
      <footer class="workspace-footer">
        <span>ZHONGJIE · 用智能，回应土地。</span
        ><span>让种植多一份从容 <Icon name="leaf" :size="13" /></span>
      </footer>
    </div>
    <dialog
      ref="loginDialog"
      class="login-dialog"
      @click="$event.target === loginDialog && loginDialog?.close()"
    >
      <button
        class="icon-button dialog-close"
        aria-label="关闭登录"
        @click="loginDialog?.close()"
      >
        <Icon name="close" /></button
      ><span class="brand-symbol"><Icon name="leaf" :size="27" /></span
      ><span class="eyebrow">WELCOME TO ZHONGJIE</span>
      <h2>回到你的农田。</h2>
      <p>登录后，助手将连接你的地块、环境记录与农事预警。</p>
      <LoginForm />
      <p class="login-bottom">
        使用已有种界账号登录 · <a href="/register">注册账号</a>
      </p>
    </dialog>
  </div>
</template>
