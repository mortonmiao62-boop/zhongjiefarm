<script setup lang="ts">
import { useAppErrors } from "../composables/useAppErrors";

const { errors, dismissError } = useAppErrors();

function reload() {
  window.location.reload();
}
</script>

<template>
  <div
    v-if="errors.length"
    class="app-error-stack"
    role="status"
    aria-live="polite"
  >
    <div v-for="error in errors" :key="error.id" class="app-error-toast">
      <span class="app-error-mark" aria-hidden="true">!</span>
      <div class="app-error-body">
        <strong>页面遇到问题</strong>
        <p>{{ error.message }}</p>
      </div>
      <button type="button" class="app-error-reload" @click="reload">
        刷新
      </button>
      <button
        type="button"
        class="app-error-close"
        aria-label="关闭提示"
        @click="dismissError(error.id)"
      >
        ×
      </button>
    </div>
  </div>
</template>

<style scoped>
.app-error-stack {
  position: fixed;
  right: 20px;
  bottom: 20px;
  z-index: 9999;
  display: flex;
  flex-direction: column;
  gap: 10px;
  max-width: min(420px, calc(100vw - 40px));
}
.app-error-toast {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 12px 14px;
  border: 1px solid rgba(181, 84, 62, 0.35);
  border-left: 3px solid var(--red);
  border-radius: 10px;
  background: var(--paper);
  color: var(--ink);
  box-shadow: 0 10px 30px rgba(25, 61, 48, 0.16);
  font-size: 13px;
}
.app-error-mark {
  flex: none;
  width: 20px;
  height: 20px;
  border-radius: 50%;
  background: var(--red);
  color: var(--paper);
  font-weight: 700;
  line-height: 20px;
  text-align: center;
}
.app-error-body {
  min-width: 0;
  flex: 1;
}
.app-error-body strong {
  display: block;
  margin-bottom: 2px;
  font-size: 13px;
}
.app-error-body p {
  margin: 0;
  color: #5c6b60;
  overflow-wrap: anywhere;
}
.app-error-reload,
.app-error-close {
  flex: none;
  border: 0;
  background: transparent;
  color: var(--green-dark);
  cursor: pointer;
  font-size: 13px;
}
.app-error-reload {
  padding: 2px 8px;
  border: 1px solid var(--gold);
  border-radius: 6px;
}
.app-error-close {
  padding: 0 2px;
  font-size: 18px;
  line-height: 1;
}
@media (max-width: 700px) {
  .app-error-stack {
    right: 12px;
    bottom: 12px;
    max-width: calc(100vw - 24px);
  }
}
</style>
