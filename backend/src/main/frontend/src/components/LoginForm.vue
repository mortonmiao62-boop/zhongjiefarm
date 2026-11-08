<script setup lang="ts">
import { ref } from "vue";
import { useUserStore } from "../stores/user";

const user = useUserStore();
const phone = ref("");
const password = ref(""); const showPassword = ref(false);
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
    <div class="password-field">
    <input
      v-model="password"
      :type="showPassword ? 'text' : 'password'"
      placeholder="密码"
      aria-label="密码"
      autocomplete="current-password"
      required
      :disabled="busy"
    />
    <button type="button" class="password-toggle" :aria-label="showPassword ? '隐藏密码' : '显示密码'" @click="showPassword = !showPassword">
      <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
        <path d="M2 12s3.5-6 10-6 10 6 10 6-3.5 6-10 6-10-6-10-6Z" />
        <circle cx="12" cy="12" r="2.5" />
        <path v-if="showPassword" d="m4 4 16 16" />
      </svg>
    </button>
    </div>
    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <button type="submit" :disabled="busy">
      {{ busy ? "登录中…" : "登录" }}
    </button>
  </form>
</template>

<style scoped>
.password-field {
  position: relative;
}
.password-field input[autocomplete="current-password"] {
  padding-right: 56px;
}
.password-toggle {
  position: absolute;
  inset: 0 4px 0 auto;
  display: grid;
  place-items: center;
  width: 44px;
  padding: 0;
  border: 0;
  border-radius: 8px;
  color: #52685c;
  background: transparent;
  cursor: pointer;
}
.password-toggle:focus-visible {
  outline: 2px solid #548d9b;
  outline-offset: -3px;
}
</style>
