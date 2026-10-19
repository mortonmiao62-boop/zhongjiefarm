import { defineStore } from "pinia";
import { ref } from "vue";
import { me as apiMe, login as apiLogin, type FarmerInfo } from "../api/farmer";

export const useUserStore = defineStore("user", () => {
  const farmer = ref<FarmerInfo | null>(null);
  const checked = ref(false);

  /** 首次进入时检查会话身份 */
  async function fetchMe() {
    try {
      farmer.value = await apiMe();
    } catch {
      farmer.value = null;
    } finally {
      checked.value = true;
    }
  }

  async function login(phone: string, password: string) {
    farmer.value = await apiLogin(phone, password);
  }

  function logout() {
    farmer.value = null;
  }

  return { farmer, checked, fetchMe, login, logout };
});
