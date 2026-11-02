<script setup lang="ts">
import { reactive, ref, watch, onBeforeUnmount } from "vue";
import { http } from "../api/client";
import { useSaveFeedback } from "../composables/useSaveFeedback";
import PageSkeleton from "./PageSkeleton.vue";
const feedback = useSaveFeedback();
const props = defineProps<{
  plotId: number;
  disabled?: boolean;
  expanded?: boolean;
}>();
const emit = defineEmits<{ (e: "saved"): void }>();
const values = reactive({
  region: "",
  growingMethod: "",
  growthStage: "",
  waterSource: "",
  sowingDate: "",
  variety: "",
});
const updatedAt = ref(0),
  loading = ref(false),
  saving = ref(false),
  error = ref(""),
  message = ref("");
let version = 0;
onBeforeUnmount(() => {
  version++;
});
watch(
  () => props.plotId,
  async (id) => {
    const v = ++version;
    feedback.reset();
    Object.keys(values).forEach(
      (key) => (values[key as keyof typeof values] = ""),
    );
    updatedAt.value = 0;
    error.value = "";
    message.value = "";
    loading.value = true;
    try {
      const data = await http.get<
        Partial<typeof values> & { updatedAt?: number }
      >(`/web/ai/fields/${id}/conditions`);
      if (v !== version) return;
      if (data) {
        for (const key of Object.keys(values) as (keyof typeof values)[])
          values[key] = data[key] || "";
        updatedAt.value = data.updatedAt || 0;
      }
    } catch (e) {
      if (v === version) error.value = (e as Error).message;
    } finally {
      if (v === version) loading.value = false;
    }
  },
  { immediate: true },
);
async function save() {
  if (saving.value || loading.value || props.disabled) return;
  const v = version,
    id = props.plotId;
  saving.value = true;
  error.value = "";
  message.value = "";
  try {
    const data = await http.post<{ updatedAt: number }>(
      `/web/ai/fields/${id}/conditions`,
      { ...values },
    );
    if (v !== version) return;
    updatedAt.value = data.updatedAt;
    message.value = "已保存为自报条件。下次分析会读取，旧分析不会自动改写。";
    feedback.success();
    emit("saved");
  } catch (e) {
    if (v === version) error.value = (e as Error).message;
  } finally {
    saving.value = false;
  }
}
</script>
<template>
  <details class="field-conditions" :open="props.expanded">
    <summary>维护田块条件 · 地区、生育期与水源</summary>
    <p>未知项可留空；更换作物后请核对。</p>
    <p v-if="updatedAt" class="small-label">
      本次作物条件更新于 {{ new Date(updatedAt).toLocaleString("zh-CN") }}
    </p>
    <PageSkeleton v-if="loading" kind="conditions" />
    <p v-if="error" class="error-banner" role="alert">{{ error }}</p>
    <p v-if="message" role="status">{{ message }}</p>
    <form v-show="!loading" @submit.prevent="save">
      <fieldset :disabled="loading || saving || disabled">
        <label
          >所在地区<input
            v-model="values.region"
            maxlength="80"
            placeholder="例如：山东省泰安市某县"
        /></label>
        <label
          >种植方式<select aria-label="种植方式" v-model="values.growingMethod">
            <option value="">待确认</option>
            <option
              v-for="s in ['露地', '大棚', '日光温室', '其他设施']"
              :key="s"
            >
              {{ s }}
            </option>
          </select></label
        >
        <label
          >当前生育期<input
            v-model="values.growthStage"
            maxlength="60"
            placeholder="按实际情况填写，不清楚可留空"
        /></label>
        <label
          >实际水源与灌溉条件<input
            v-model="values.waterSource"
            maxlength="100"
            placeholder="例如：可滴灌，或主要依赖降雨"
        /></label>
        <label
          >已发生的播种或移栽日期<input v-model="values.sowingDate" type="date"
        /></label>
        <label>品种名称<input v-model="values.variety" maxlength="60" /></label>
        <button
          class="button secondary"
          :class="{ 'save-success': feedback.succeeded.value }"
          :disabled="feedback.succeeded.value"
        >
          {{
            saving
              ? "正在保存…"
              : feedback.succeeded.value
                ? "✓ 已保存"
                : "保存田块条件"
          }}
        </button>
      </fieldset>
    </form>
  </details>
</template>
<style scoped>
fieldset {
  border: 0;
  padding: 0;
  min-width: 0;
  display: grid;
  gap: 12px;
}
.field-conditions {
  margin: 16px 0;
}
input,
select {
  width: 100%;
  box-sizing: border-box;
  padding: 12px;
  border: 1px solid #d5dfd0;
  border-radius: 8px;
  background: white;
  font: inherit;
  min-height: 46px;
}
label {
  display: grid;
  gap: 7px;
  font-size: 14px;
}
p {
  overflow-wrap: anywhere;
}
</style>
