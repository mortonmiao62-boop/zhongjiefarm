import { defineStore } from "pinia";
import { ref } from "vue";
/** Photos are kept only in memory, never URL/localStorage. */
export const useAgentDraft = defineStore("agentDraft", () => {
  const image = ref("");
  return { image };
});
