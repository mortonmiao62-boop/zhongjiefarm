<script setup lang="ts">
import { ref } from "vue";
import { http } from "../api/client";
const emit = defineEmits<{ (e: "registered"): void }>();
const name = ref(""),
  phone = ref(""),
  password = ref(""),
  confirm = ref(""),
  busy = ref(false),
  error = ref("");
async function submit() {
  if (busy.value) return;
  error.value = "";
  if (!name.value.trim()) {
    error.value = "请输入姓名";
    return;
  }
  if (!/^1[3-9]\d{9}$/.test(phone.value.trim())) {
    error.value = "请输入有效手机号";
    return;
  }
  if (password.value.length < 6) {
    error.value = "密码至少6位";
    return;
  }
  if (password.value !== confirm.value) {
    error.value = "两次密码不一致";
    return;
  }
  busy.value = true;
  try {
    await http.post("/web/farmer/add", {
      farmerName: name.value.trim(),
      phone: phone.value.trim(),
      loginPass: password.value,
    });
    emit("registered");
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
      v-model="name"
      aria-label="姓名"
      placeholder="姓名"
      autocomplete="name"
      maxlength="50"
      required
      :disabled="busy"
    />
    <input
      v-model="phone"
      aria-label="手机号"
      placeholder="手机号"
      type="tel"
      autocomplete="username"
      maxlength="11"
      required
      :disabled="busy"
    />
    <input
      v-model="password"
      aria-label="设置密码"
      placeholder="密码（至少6位）"
      type="password"
      autocomplete="new-password"
      minlength="6"
      maxlength="128"
      required
      :disabled="busy"
    />
    <input
      v-model="confirm"
      aria-label="确认密码"
      placeholder="确认密码"
      type="password"
      autocomplete="new-password"
      required
      :disabled="busy"
    />
    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <button type="submit" :disabled="busy">
      {{ busy ? "注册中…" : "注册" }}
    </button>
  </form>
</template>
