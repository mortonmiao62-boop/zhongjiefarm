<script setup lang="ts">
import { computed, ref, watch } from "vue";
import { useRouter } from "vue-router";
import { runs, type AgentRun } from "../api/runs";
const props = defineProps<{ run: AgentRun; busy?: boolean }>();
const emit = defineEmits<{
  (e: "saved", run: AgentRun): void;
  (e: "cite", id: string): void;
}>();
const router = useRouter(),
  selected = ref<number | null>(null),
  note = ref(""),
  saving = ref(false),
  error = ref("");
watch(
  () => props.run.id,
  () => {
    selected.value = props.run.planting?.selectedCropId ?? null;
    note.value = props.run.planting?.note || "";
    error.value = "";
  },
  { immediate: true },
);
const active = computed(() =>
  props.run.planting?.candidates.find(
    (c) => c.cropId === (props.run.planting?.selectedCropId ?? selected.value),
  ),
);
const saved = computed(() => props.run.status === "planting_saved");
const reviewable = computed(() =>
  ["planting_review", "planting_saved"].includes(props.run.status),
);
async function save() {
  if (!active.value || !props.run.planting || saving.value || props.busy)
    return;
  saving.value = true;
  error.value = "";
  try {
    const result = await runs.confirmPlanting(props.run.id, {
      revision: props.run.planting.revision,
      cropId: active.value.cropId,
      note: note.value.trim(),
    });
    emit("saved", result);
  } catch (e) {
    error.value = (e as Error).message;
  } finally {
    saving.value = false;
  }
}
function preview(cropId: number) {
  router.push({
    path: "/",
    query: { previewRun: props.run.id, crop: String(cropId) },
  });
}
</script>
<template>
  <section v-if="run.planting" class="planting-recommendations">
    <div class="planting-result-heading">
      <span class="eyebrow">COMPARE · PREVIEW · PLAN</span>
      <h3>这一季，可以从这些作物开始。</h3>
      <p>
        {{
          run.plotId == null
            ? "示意预留地 · 规划备忘"
            : "真实休耕地 · 条件性规划"
        }}，建议仍需结合当地品种和现场条件核实。
      </p>
    </div>
    <div class="planting-candidates">
      <article
        v-for="(c, i) in run.planting.candidates"
        :key="c.cropId"
        class="crop-candidate"
        :class="{
          chosen: (run.planting.selectedCropId ?? selected) === c.cropId,
        }"
      >
        <div class="candidate-heading">
          <span class="candidate-number">0{{ i + 1 }}</span>
          <h4>{{ c.cropName }}</h4>
          <small v-if="saved && run.planting.selectedCropId === c.cropId"
            >已保存</small
          >
        </div>
        <p class="candidate-reason">{{ c.reason }}</p>
        <b>适用前提</b>
        <ul>
          <li v-for="s in c.conditions" :key="s">{{ s }}</li>
        </ul>
        <b>留意风险</b>
        <ul class="candidate-risks">
          <li v-for="s in c.risks" :key="s">{{ s }}</li>
        </ul>
        <small class="candidate-evidence"
          >依据：<button
            v-for="id in c.evidenceIds"
            :key="id"
            class="text-link"
            type="button"
            @click="emit('cite', id)"
          >
            {{ id }}
          </button></small
        >
        <div class="candidate-actions">
          <button
            type="button"
            class="button secondary"
            :disabled="!reviewable || saving || busy"
            @click="preview(c.cropId)"
          >
            在 3D 农场预览 ↗</button
          ><button
            v-if="!saved"
            type="button"
            class="button secondary"
            :aria-pressed="selected === c.cropId"
            :disabled="!reviewable || saving || busy"
            @click="selected = c.cropId"
          >
            {{ selected === c.cropId ? "已选择" : "选择此作物" }}
          </button>
        </div>
      </article>
    </div>
    <div v-if="run.planting.missingInfo.length" class="planting-missing">
      <b>保存前请留意这些未确认信息</b>
      <ul>
        <li v-for="s in run.planting.missingInfo" :key="s">{{ s }}</li>
      </ul>
    </div>
    <div v-if="saved" class="order-receipt" role="status">
      <div>
        <b>种植规划已保存 · {{ active?.cropName }}</b>
        <p>{{ run.planting.note || "未填写附加备注" }}</p>
        <small
          >{{ new Date(run.planting.savedAt!).toLocaleString("zh-CN") }} ·
          未执行种植，未修改地块登记</small
        >
      </div>
    </div>
    <template v-else-if="run.status === 'planting_review'"
      ><label class="plan-remark"
        >规划备注（选填，最多 400 字）<textarea
          v-model="note"
          maxlength="400"
          rows="2"
          :disabled="saving || busy"
        />
      </label>
      <p class="small-label">
        确认后仅保存本次候选和条件，不会种植、下单或改变地块状态。建议有效期 24
        小时。
      </p>
      <button
        type="button"
        class="button primary"
        :disabled="!active || saving || busy"
        @click="save"
      >
        {{
          saving
            ? "正在保存…"
            : `确认保存${active ? "「" + active.cropName + "」" : "种植"}规划`
        }}
      </button></template
    >
    <p v-if="error" class="error-banner" role="alert">{{ error }}</p>
  </section>
</template>
<style>
.planting-recommendations {
  margin: 26px 0 0;
}
.planting-result-heading {
  margin-bottom: 18px;
}
.planting-result-heading h3 {
  font-size: 21px;
  margin: 8px 0;
  color: #5b477d;
}
.planting-result-heading p {
  font-size: 12px;
  color: #7b7388;
}
.planting-candidates {
  display: grid;
  gap: 14px;
}
.crop-candidate {
  padding: 21px;
  border: 1px solid #dfd3ed;
  border-radius: 12px;
  background: linear-gradient(120deg, #fff, #f9f6fc);
}
.crop-candidate.chosen {
  border-color: #9373b6;
  box-shadow: 0 0 0 2px #e9dff5;
}
.candidate-heading {
  display: flex;
  gap: 10px;
  align-items: center;
}
.candidate-heading h4 {
  margin: 0;
  font-size: 20px;
  color: #5a4674;
}
.candidate-number {
  font: 18px Georgia;
  color: #a58bba;
}
.candidate-heading > small {
  margin-left: auto;
  color: #397852;
  background: #e7f4e8;
  padding: 3px 8px;
  border-radius: 4px;
}
.candidate-reason {
  font-size: 13px;
  color: #645776;
  margin: 13px 0;
}
.crop-candidate > b {
  font-size: 12px;
  color: #627c64;
}
.crop-candidate ul {
  font-size: 12px;
  padding-left: 18px;
  margin: 6px 0 12px;
}
.candidate-risks {
  color: #9c713f;
}
.candidate-evidence {
  font-size: 10px;
  color: #64879a;
}
.candidate-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 14px;
}
.candidate-actions .button {
  font-size: 11px;
  min-height: 36px;
  padding: 8px 12px;
}
.candidate-actions button[aria-pressed="true"] {
  background: #e9ddf5 !important;
}
.planting-missing {
  background: #fff4df;
  padding: 15px 18px;
  border-radius: 8px;
  font-size: 12px;
  color: #967134;
  margin-top: 15px;
}
.planting-missing ul {
  margin-bottom: 0;
}
.planting-recommendations > .button {
  margin-top: 15px;
}
</style>
