import { ref } from "vue";

export interface AppError {
  id: number;
  message: string;
  at: number;
}

const errors = ref<AppError[]>([]);
let sequence = 0;

export function useAppErrors() {
  function pushError(raw: string) {
    const message = (raw || "页面遇到问题，请刷新后重试").trim().slice(0, 180);
    const last = errors.value[errors.value.length - 1];
    if (last && last.message === message && Date.now() - last.at < 3000) return;
    errors.value.push({ id: ++sequence, message, at: Date.now() });
    if (errors.value.length > 3) errors.value.shift();
  }

  function dismissError(id: number) {
    errors.value = errors.value.filter((error) => error.id !== id);
  }

  function clearErrors() {
    errors.value = [];
  }

  return { errors, pushError, dismissError, clearErrors };
}
