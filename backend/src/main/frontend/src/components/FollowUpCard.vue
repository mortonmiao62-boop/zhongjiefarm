<script setup lang="ts">
import { reactive, watch } from "vue";
import type { AgentRun } from "../api/runs";
const props = defineProps<{ run: AgentRun; busy: boolean }>();
const emit = defineEmits<{
  (e: "answer", answers: Record<string, string>): void;
}>();
const values = reactive<Record<string, string>>({});
watch(
  () => props.run.id,
  () => {
    Object.keys(values).forEach((k) => delete values[k]);
  },
);
function submit() {
  if (props.busy || props.run.followUps?.some((q) => !values[q.id]?.trim()))
    return;
  emit("answer", { ...values });
}
</script>
<template>
  <form
    v-if="run.followUps?.length && run.status === 'needs_input'"
    class="follow-up-card"
    @submit.prevent="submit"
  >
    <span class="eyebrow">ONE MORE PIECE OF THE PICTURE</span>
    <h3>补上这些事实，再往下判断。</h3>
    <fieldset v-for="q in run.followUps" :key="q.id" :disabled="busy">
      <legend>{{ q.question }}</legend>
      <p>{{ q.reason }}</p>
      <div class="follow-up-options">
        <button
          v-for="option in [...new Set([...q.options, '暂不清楚'])]"
          :key="option"
          type="button"
          :aria-pressed="values[q.id] === option"
          @click="values[q.id] = option"
        >
          {{ option }}
        </button>
      </div>
      <label
        >补充回答<input
          v-model="values[q.id]"
          :aria-label="q.question"
          required
          maxlength="200"
          placeholder="选择上面的选项，或填写现场情况"
      /></label>
    </fieldset>
    <p class="small-label">
      回答仅作为用户自报事实。提交后创建新一轮分析，保留本轮记录。
    </p>
    <button
      class="button primary"
      :disabled="busy || run.followUps.some((q) => !values[q.id]?.trim())"
    >
      补充并重新分析
    </button>
  </form>
</template>
<style>
.follow-up-card {
  margin: 22px 0;
  padding: 22px;
  background: #f0f6f2;
  border: 1px solid #ceded2;
  border-radius: 12px;
}
.follow-up-card h3 {
  margin: 10px 0 20px;
  color: #315b48;
}
.follow-up-card fieldset {
  border: 0;
  margin: 0 0 20px;
  padding: 0;
  min-width: 0;
}
.follow-up-card legend {
  font-size: 14px;
  font-weight: 600;
}
.follow-up-card fieldset p {
  font-size: 12px;
  color: #66796e;
  margin: 7px 0;
}
.follow-up-options {
  display: flex;
  flex-wrap: wrap;
  gap: 7px;
  margin: 10px 0;
}
.follow-up-options button {
  border: 1px solid #bdcfc2;
  padding: 7px 10px;
  border-radius: 20px;
  background: white;
  color: #3b5d47;
  font: inherit;
  font-size: 12px;
  cursor: pointer;
}
.follow-up-options button[aria-pressed="true"] {
  background: #315b48;
  color: white;
}
.follow-up-card label {
  display: grid;
  gap: 7px;
  font-size: 11px;
}
.follow-up-card input {
  width: 100%;
  box-sizing: border-box;
  border: 1px solid #cbd9cd;
  border-radius: 6px;
  padding: 10px;
  font: inherit;
  background: white;
  color: #304b3d;
}
</style>
