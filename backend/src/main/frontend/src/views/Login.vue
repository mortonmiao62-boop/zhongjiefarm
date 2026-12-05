<script setup lang="ts">
import { computed, onMounted, onBeforeUnmount, ref, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import { useUserStore } from "../stores/user";
import LoginForm from "../components/LoginForm.vue";
import RegisterForm from "../components/RegisterForm.vue";
import brandLogo from "../assets/brand/zhongjie-logo-optimized.png";
import type { FarmWorld } from "../components/farmWorld";
const host = ref<HTMLElement>(),
  user = useUserStore(),
  route = useRoute(),
  router = useRouter();
const registering = computed(() => route.path === "/register");
const animated = ref(true),
  backgroundReady = ref(false);
function toggleBackground() {
  animated.value = !animated.value;
  world?.motion(animated.value);
  world?.ambient(animated.value);
}
let world: FarmWorld | undefined,
  disposed = false;
watch(
  () => user.farmer,
  (farmer) => {
    if (!farmer) return;
    const target = route.query.redirect;
    void router.replace(
      typeof target === "string" &&
        target.startsWith("/") &&
        !target.startsWith("//") &&
        !target.startsWith("/login")
        ? target
        : "/",
    );
  },
);
onMounted(async () => {
  if (
    matchMedia("(prefers-reduced-motion: reduce)").matches ||
    innerWidth < 700
  )
    return;
  try {
    const { createFarmWorld } = await import("../components/farmWorld");
    if (disposed || !host.value) return;
    world = createFarmWorld(
      host.value,
      () => {},
      () => world?.active(false),
    );
    world.fields([
      { key: 1, name: "", crop: "小麦", fallow: false, warning: false },
      { key: 2, name: "", crop: "玉米", fallow: false, warning: false },
      { key: 3, name: "", crop: "番茄", fallow: false, warning: false },
    ]);
    world.lighting("sunset");
    world.intro();
    world.ambient(true);
    backgroundReady.value = true;
  } catch {
    world?.dispose();
    world = undefined;
  }
});
onBeforeUnmount(() => {
  disposed = true;
  world?.dispose();
});
</script>
<template>
  <main class="login-page">
    <button
      v-if="backgroundReady"
      class="background-motion"
      :aria-pressed="animated"
      @click="toggleBackground"
    >
      {{ animated ? "暂停动效" : "开启动效" }}
    </button>
    <div class="login-landscape" aria-hidden="true">
      <div class="landscape-sun"></div>
      <div ref="host" class="login-world"></div>
      <div class="landscape-caption">
        <span>ZHONGJIE</span>
        <p>每一季，都有新的生长。</p>
      </div>
    </div>
    <section
      class="login-card"
      :aria-label="registering ? '注册种界' : '登录种界'"
    >
      <a class="login-brand" href="#/login" aria-label="种界登录"
        ><img :src="brandLogo" alt="种界 ZHONGJIE" width="200" height="80"
      /></a>
      <div class="login-welcome">
        <h1>{{ registering ? "创建账号" : "回到你的农田" }}</h1>
      </div>
      <RegisterForm
        v-if="registering"
        @registered="
          router.replace({
            path: '/login',
            query: {
              registered: '1',
              ...(typeof route.query.redirect === 'string'
                ? { redirect: route.query.redirect }
                : {}),
            },
          })
        "
      />
      <template v-else
        ><p v-if="route.query.registered === '1'" role="status">
          注册成功，请登录
        </p>
        <LoginForm
      /></template>
      <p class="login-register">
        <router-link
          :to="{
            path: registering ? '/login' : '/register',
            query:
              typeof route.query.redirect === 'string'
                ? { redirect: route.query.redirect }
                : {},
          }"
          >{{
            registering ? "已有账号？登录" : "还没有账号？注册"
          }}</router-link
        >
      </p>
      <a v-if="!registering" href="/admin/login" class="admin-entry">管理员入口 ↗</a>
    </section>
  </main>
</template>
<style scoped>
.login-page {
  position: relative;
  min-height: 100svh;
  display: grid;
  grid-template-columns: minmax(0, 1fr) 460px;
  background: #f6f4ef;
  color: #293b35;
  overflow: hidden;
}
.background-motion {
  position: absolute;
  left: 28px;
  top: 24px;
  z-index: 3;
  border: 1px solid #66837055;
  border-radius: 24px;
  background: #fff9;
  padding: 10px 16px;
  color: #345846;
  cursor: pointer;
}
.login-landscape {
  position: relative;
  min-height: 700px;
  background:
    radial-gradient(ellipse at 25% 20%, #f9e8bc, transparent 48%),
    linear-gradient(145deg, #d9e9e8, #eee5d3);
  overflow: hidden;
}
.landscape-sun {
  position: absolute;
  width: 180px;
  height: 180px;
  border-radius: 50%;
  background: #ffe5a0;
  box-shadow: 0 0 100px #ffefc4;
  left: 16%;
  top: 12%;
}
.login-world {
  position: absolute;
  inset: 12% -12% 0;
  pointer-events: none;
}
.login-world :deep(canvas) {
  width: 100%;
  height: 100%;
}
.landscape-caption {
  position: absolute;
  left: 7%;
  bottom: 7%;
  pointer-events: none;
}
.landscape-caption span {
  letter-spacing: 0.35em;
  font-size: 12px;
}
.landscape-caption p {
  font-family: serif;
  font-size: 30px;
  margin: 12px 0;
}
.login-card {
  padding: 65px 55px;
  display: flex;
  flex-direction: column;
  justify-content: center;
  background: #fffefa;
  box-shadow: -20px 0 90px #334b3620;
  z-index: 1;
}
.login-brand {
  font-family: serif;
  font-size: 34px;
  font-weight: 700;
  color: #285647;
  text-decoration: none;
}
.login-brand img {
  display: block;
  width: 200px;
  max-width: 100%;
  height: auto;
}
.login-brand span {
  display: block;
  letter-spacing: 0.28em;
  font: 10px sans-serif;
  margin-top: 8px;
}
.login-welcome {
  margin: 65px 0 28px;
}
.login-welcome h1 {
  font-family: serif;
  font-size: 29px;
  margin: 0 0 10px;
}
.login-welcome p {
  font-size: 14px;
  color: #718476;
}
.login-card :deep(.login-form) {
  display: grid;
  gap: 16px;
}
.login-card :deep(input) {
  width: 100%;
  box-sizing: border-box;
  background: #f6f5f1;
  border: 1px solid #dedfd7;
  border-radius: 12px;
  padding: 16px;
  font: inherit;
  min-width: 0;
}
.login-card :deep(input:focus) {
  outline: 2px solid #548d9b;
  outline-offset: 2px;
}
.login-card :deep(button[type="submit"]) {
  padding: 16px;
  border: 0;
  border-radius: 12px;
  background: #285647;
  color: white;
  font: inherit;
  cursor: pointer;
}
.login-card :deep(button:disabled) {
  opacity: 0.6;
}
.login-register {
  font-size: 13px;
  color: #788477;
  margin-top: 25px;
}
.login-register a {
  color: #285647;
  margin-left: 8px;
}
@media (max-width: 900px) {
  .login-page {
    grid-template-columns: minmax(0, 1fr) 390px;
  }
  .login-card {
    padding: 40px;
  }
}
@media (max-width: 700px) {
  .login-page {
    display: flex;
    flex-direction: column;
    justify-content: center;
    padding: 24px;
    box-sizing: border-box;
    background: radial-gradient(at 10% 10%, #f5e6c2, #dce9e9 55%, #f6f4ef);
  }
  .login-landscape {
    display: none;
  }
  .login-card {
    border-radius: 24px;
    padding: 38px 28px;
    box-shadow: 0 20px 70px #36563c18;
  }
  .login-welcome {
    margin-top: 38px;
  }
}
.admin-entry { align-self: flex-start; margin-top: 12px; font-size: 12px; color: #52685c; }
</style>
