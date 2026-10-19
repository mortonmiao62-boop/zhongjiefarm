<script setup lang="ts">
import { ref } from "vue";
import { useUserStore } from "../stores/user";

const user = useUserStore();
const phone = ref("");
const password = ref("");
const error = ref("");
const busy = ref(false);

async function submit() {
  if (!phone.value || !password.value) {
    error.value = "请输入手机号和密码";
    return;
  }
  busy.value = true;
  error.value = "";
  try {
    await user.login(phone.value, password.value);
  } catch (e) {
    error.value = (e as Error).message;
  } finally {
    busy.value = false;
  }
}
</script>

<template>
  <form class="login-form" @submit.prevent="submit">
    <input
      v-model="phone"
      type="tel"
      placeholder="手机号"
      aria-label="手机号"
      autocomplete="username"
      required
      :disabled="busy"
    />
    <input
      v-model="password"
      type="password"
      placeholder="密码"
      aria-label="密码"
      autocomplete="current-password"
      required
      :disabled="busy"
    />
    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <button type="submit" :disabled="busy">
      {{ busy ? "登录中…" : "登录" }}
    </button>
  </form>
</template>
