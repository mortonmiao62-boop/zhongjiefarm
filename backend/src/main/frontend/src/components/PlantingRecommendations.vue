<script setup lang="ts">
import { computed, ref, watch, onBeforeUnmount, nextTick } from "vue";
import { useRouter } from "vue-router";
import { runs, type AgentRun } from "../api/runs";
import PlantingScene from "./PlantingScene.vue";
import { useSaveFeedback } from "../composables/useSaveFeedback";
import { useFarmStore } from "../stores/farm";
const farm = useFarmStore(),
  sowingDate = ref("");
async function startPlanting() {
  if (saving.value || !props.run.planting || !sowingDate.value) return;
  const v = version,
    id = props.run.id;
  saving.value = true;
  error.value = "";
  try {
    const result = await runs.startPlanting(id, {
      revision: props.run.planting.revision,
      occurredAt: new Date(sowingDate.value + "T00:00:00+08:00").getTime(),
    });
    if (v !== version) return;
    emit("saved", result);
    await farm.load();
  } catch (e) {
    if (v === version) error.value = (e as Error).message;
  } finally {
    if (v === version) saving.value = false;
  }
}
const feedback = useSaveFeedback();
const props = defineProps<{ run: AgentRun; busy?: boolean }>();
const previewPanel = ref<HTMLElement>();
const emit = defineEmits<{ saved: [run: AgentRun]; cite: [id: string] }>();
const router = useRouter(),
  selected = ref<number | null>(null),
  note = ref(""),
  saving = ref(false),
  error = ref(""),
  previous = ref<AgentRun>(),
  comparisonError = ref("");
let version = 0;
watch(
  () => props.run.id,
  async () => {
    const current = ++version;
    feedback.reset();
    sowingDate.value = "";
    selected.value = props.run.planting?.selectedCropId ?? null;
    note.value = props.run.planting?.note || "";
    error.value = "";
    saving.value = false;
    previous.value = undefined;
    comparisonError.value = "";
    if (props.run.previousRunId)
      try {
        const old = await runs.get(props.run.previousRunId);
        if (
          current === version &&
          old.mode === "planting" &&
          old.plotId === props.run.plotId
        )
          previous.value = old;
      } catch {
        if (current === version)
          comparisonError.value = "上一轮候选暂未读到，本轮结果仍可查看";
      }
  },
  { immediate: true },
);
onBeforeUnmount(() => version++);
const active = computed(() =>
  props.run.planting?.candidates.find(
    (c) => c.cropId === (selected.value ?? props.run.planting?.selectedCropId),
  ),
);
const saved = computed(() => props.run.status === "planting_saved");
const savedName = computed(
  () =>
    props.run.planting?.candidates.find(
      (c) => c.cropId === props.run.planting?.selectedCropId,
    )?.cropName,
);
const reviewable = computed(() =>
  ["planting_review", "planting_saved"].includes(props.run.status),
);
const differences = computed(() => {
  const before = previous.value?.planting?.candidates,
    after = props.run.planting?.candidates;
  if (!before || !after) return [];
  const changes: string[] = [];
  for (const item of after) {
    const old = before.find((c) => c.cropId === item.cropId);
    if (!old) changes.push("新增候选：" + item.cropName);
    else {
      if (old.reason !== item.reason)
        changes.push(item.cropName + "：" + old.reason + " → " + item.reason);
      if (JSON.stringify(old.conditions) !== JSON.stringify(item.conditions))
        changes.push(
          item.cropName + "的适用条件调整为：" + item.conditions.join("；"),
        );
      if (JSON.stringify(old.risks) !== JSON.stringify(item.risks))
        changes.push(
          item.cropName + "的风险提示调整为：" + item.risks.join("；"),
        );
    }
  }
  for (const old of before)
    if (!after.some((c) => c.cropId === old.cropId))
      changes.push("不再列为候选：" + old.cropName);
  return changes;
});
async function choose(cropId: number) {
  if (!reviewable.value || saving.value || props.busy) return;
  selected.value = cropId;
  await nextTick();
  previewPanel.value?.scrollIntoView({
    block: "nearest",
    behavior: matchMedia("(prefers-reduced-motion:reduce)").matches
      ? "auto"
      : "smooth",
  });
}
function fullPreview() {
  if (props.run.planting?.startedAt && props.run.plotId != null) {
    void router.push({ path: "/", query: { plot: String(props.run.plotId) } });
    return;
  }
  if (active.value)
    void router.push({
      path: "/",
      query: { previewRun: props.run.id, crop: String(active.value.cropId) },
    });
}
async function save() {
  if (
    !active.value ||
    !props.run.planting ||
    saving.value ||
    props.busy ||
    saved.value
  )
    return;
  const current = version;
  saving.value = true;
  error.value = "";
  try {
    const result = await runs.confirmPlanting(props.run.id, {
      revision: props.run.planting.revision,
      cropId: active.value.cropId,
      note: note.value.trim(),
    });
    if (current === version) {
      feedback.success();
      emit("saved", result);
    }
  } catch (e) {
    if (current === version) error.value = (e as Error).message;
  } finally {
    if (current === version) saving.value = false;
  }
}
</script>
<template>
  <section v-if="run.planting" class="planting-recommendations">
    <p class="small-label">
      本次仅比较番茄、小麦、玉米，不代表当地全部可种作物。
    </p>
    <div
      v-if="saved"
      class="planning-next-step"
      :data-stage="run.planting.startedAt ? 'started' : 'saved'"
      role="status"
    >
      <span>{{ run.planting.startedAt ? "种植已登记" : "规划已保存" }}</span
      ><b>{{
        run.planting.startedAt
          ? "接下来，记录田间变化"
          : run.plotId == null
            ? "下一步：登记真实田块"
            : "下一步：实际播种后确认日期"
      }}</b
      ><router-link
        v-if="run.planting.startedAt && run.plotId != null"
        class="button primary"
        :to="{
          path: '/fields',
          query: { plot: String(run.plotId), tab: 'record' },
        }"
        >记录这块田的农事</router-link
      ><router-link
        v-else-if="run.plotId == null"
        class="button secondary"
        :to="{ path: '/fields', query: { new: '1', tab: 'profile' } }"
        >登记真实田块</router-link
      >
    </div>
    <div class="planting-result-heading">
      <h3>候选作物</h3>
      <p>
        {{ run.plotId == null ? "示意预留地" : "真实休耕地" }} ·
        按条件比较，不代表适种排名
      </p>
    </div>
    <details v-if="previous?.planting" class="planning-comparison">
      <summary>
        与上次比较 ·
        {{
          differences.length
            ? differences.length + "项变化"
            : "候选与理由未变化"
        }}
      </summary>
      <ul>
        <li v-for="change in differences" :key="change">{{ change }}</li>
      </ul>
      <p v-if="!differences.length">候选与推荐理由未变化，仍需核对本轮条件。</p>
    </details>
    <p v-if="comparisonError" class="small-label">{{ comparisonError }}</p>
    <div v-if="run.planting.missingInfo.length" class="planning-uncertain">
      <b>还有 {{ run.planting.missingInfo.length }} 项条件待核实</b>
      <ul>
        <li v-for="item in run.planting.missingInfo" :key="item">{{ item }}</li>
      </ul>
    </div>
    <div class="planning-decisions">
      <div class="planting-candidates">
        <article
          v-for="c in run.planting.candidates"
          :key="c.cropId"
          class="crop-candidate"
          :class="{ chosen: active?.cropId === c.cropId }"
        >
          <div class="candidate-heading">
            <span class="candidate-symbol" :data-crop="c.cropName">{{
              c.cropName.slice(0, 1)
            }}</span>
            <h4>{{ c.cropName }}</h4>
            <small v-if="saved && run.planting.selectedCropId === c.cropId"
              >已保存</small
            >
          </div>
          <p class="candidate-reason">{{ c.reason }}</p>
          <b>适用条件</b>
          <ul>
            <li v-for="s in c.conditions" :key="s">{{ s }}</li>
          </ul>
          <b>主要风险</b>
          <ul class="candidate-risks">
            <li v-for="s in c.risks" :key="s">{{ s }}</li>
          </ul>
          <details class="candidate-evidence">
            <summary>查看依据（{{ c.evidenceIds.length }}）</summary>
            <button
              v-for="id in c.evidenceIds"
              :key="id"
              class="text-link"
              type="button"
              @click="emit('cite', id)"
            >
              {{ id }}
            </button>
          </details>
          <div class="candidate-actions">
            <button
              type="button"
              class="button secondary"
              :aria-pressed="active?.cropId === c.cropId"
              :disabled="!reviewable || saving || busy"
              @click="choose(c.cropId)"
            >
              {{ active?.cropId === c.cropId ? "正在预览" : "选择并预览" }}
            </button>
          </div>
        </article>
      </div>
      <section v-if="active" ref="previewPanel" class="planning-live-preview">
        <header>
          <h4>
            {{ active.cropName }}
            <span>{{
              saved && run.planting.selectedCropId === active.cropId
                ? run.planting.startedAt
                  ? "已确认播种"
                  : "已保存规划"
                : "尚未保存"
            }}</span>
          </h4>
          <button type="button" class="text-link" @click="fullPreview">
            {{
              run.planting.startedAt ? "查看已播种田块 ↗" : "在 3D 农场预览 ↗"
            }}
          </button>
        </header>
        <PlantingScene
          :crop-id="active.cropId"
          :crop-name="active.cropName"
          :plot-name="run.plotCode"
        />
      </section>
      <p v-else class="planning-preview-empty">
        选择一种候选，在这里比较 3D 外观。
      </p>
    </div>
    <div v-if="saved" class="order-receipt" role="status">
      <button
        v-if="feedback.succeeded.value"
        type="button"
        class="button save-success"
        disabled
      >
        ✓ 已保存
      </button>
      <div>
        <b>种植规划已保存 · {{ savedName }}</b>
        <p>{{ run.planting.note || "未填写附加备注" }}</p>
        <small
          >{{ new Date(run.planting.savedAt!).toLocaleString("zh-CN") }} ·
          {{
            run.planting.startedAt ? "已确认实际播种" : "尚未确认实际播种"
          }}</small
        >
      </div>
    </div>
    <small v-if="saved && run.planting.startedAt"
      >实际播种日期：{{
        new Date(run.planting.startedAt).toLocaleDateString("zh-CN", {
          timeZone: "Asia/Shanghai",
        })
      }}</small
    >
    <details
      v-if="saved && run.plotId != null && !run.planting.startedAt"
      class="planting-start"
    >
      <summary>我已实际播种</summary>
      <p>仅在实际完成整块地播种后确认，将更新田块作物并开始新一茬。</p>
      <label
        >实际播种日期<input
          type="date"
          v-model="sowingDate"
          :max="
            new Date().toLocaleDateString('sv-SE', {
              timeZone: 'Asia/Shanghai',
            })
          "
      /></label>
      <button
        type="button"
        class="button primary"
        :disabled="saving || busy || !sowingDate"
        @click="startPlanting"
      >
        确认已播种 {{ savedName }}
      </button>
    </details>
    <p v-if="saved && run.plotId == null" class="small-label">
      示意规划不改变农田。请先登记真实休耕地，再为它制定规划。
    </p>
    <template v-else-if="run.status === 'planting_review'"
      ><label class="plan-remark"
        >规划备注（选填）<textarea
          v-model="note"
          maxlength="400"
          rows="2"
          :disabled="saving || busy"
        />
      </label>
      <p class="small-label">确认后保存候选和条件，建议有效期24小时。</p>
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
  background: #e6efda !important;
}
.planting-recommendations > .button {
  margin-top: 15px;
}
</style>
