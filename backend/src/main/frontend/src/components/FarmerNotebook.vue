<script setup lang="ts">
import RecordPhoto from "./RecordPhoto.vue";
import { formatDate } from "../utils/date";
import { computed, ref, watch, onActivated } from "vue";
import { useRouter } from "vue-router";
import FieldConditionsForm from "./FieldConditionsForm.vue";
import { useSaveFeedback } from "../composables/useSaveFeedback";
import { http } from "../api/client";
import { useFarmStore } from "../stores/farm";
import { useUserStore } from "../stores/user";
import type { AgentRun } from "../api/runs";
const props = defineProps<{
  disabled?: boolean;
  standalone?: boolean;
  section?: "profile" | "record" | "history";
  createNew?: boolean;
}>();
const emit = defineEmits<{
  (e: "continue", runId: string): void;
  (e: "field-saved", id: number): void;
}>();
const linkedAdvice = ref<{
  runId: string;
  actionIndex: number;
  action: string;
} | null>(null);
const savedAdvice = ref("");
const router = useRouter();
function localNow() {
  const d = new Date();
  return new Date(d.getTime() - d.getTimezoneOffset() * 60000)
    .toISOString()
    .slice(0, 16);
}
const occurredAt = ref(localNow()),
  savedRecordPlot = ref<number | null>(null),
  finishNote = ref("");
async function finishCycle() {
  const id = farm.selectedId,
    cropId = farm.selected?.cropId;
  if (id == null || busy.value || props.disabled) return;
  busy.value = true;
  error.value = "";
  try {
    await http.post(`/web/ai/fields/${id}/finish`, {
      cropId,
      confirmed: true,
      note: finishNote.value,
    });
    await farm.load();
    await farm.select(id);
    message.value = "本茬已结束，历史记录保留。";
  } catch (e) {
    error.value = (e as Error).message;
  } finally {
    busy.value = false;
  }
}
function askFromRecord() {
  if (savedRecordPlot.value != null)
    void router.push({
      path: "/assistant",
      query: {
        plot: String(savedRecordPlot.value),
        q: "请结合我刚填写的农事记录，给出当前种植建议；先核对实际发生时间和缺少的信息。",
      },
    });
}
const recordFeedback = useSaveFeedback();
const requestInspection = ref(false);
const assistance = ref<
  {
    orderId: number;
    plotId: number;
    serviceType: string;
    orderStatus: number;
    remark: string;
    dealRemark?: string;
    dealTime?: string;
  }[]
>([]);
const assistanceError = ref("");
let assistanceVersion = 0;
async function refreshAssistance() {
  const version = ++assistanceVersion,
    farmerId = user.farmer?.farmerId,
    plotId = farm.selectedId;
  if (!farmerId || plotId == null) return;
  assistanceError.value = "";
  try {
    const rows = await http.get<typeof assistance.value>(
      `/web/order/my/${farmerId}`,
    );
    if (
      version === assistanceVersion &&
      plotId === farm.selectedId &&
      farmerId === user.farmer?.farmerId
    )
      assistance.value = (rows || [])
        .filter(
          (r) =>
            r.plotId === plotId &&
            ["人工协助", "田间巡查"].includes(r.serviceType),
        )
        .sort((a, b) => b.orderId - a.orderId);
  } catch {
    if (version === assistanceVersion)
      assistanceError.value = "协助进度暂未读到，请重试";
  }
}
onActivated(() => void refreshAssistance());
function openForAdvice(run: AgentRun, index: number) {
  if (
    props.disabled ||
    run.plotId !== farm.selectedId ||
    !run.plan?.actions[index]
  )
    return;
  if (description.value.trim() && linkedAdvice.value?.runId !== run.id) {
    error.value = "你还有未保存的记录，请先保存或清空后再关联建议。";
    openNotebook();
    return;
  }
  linkedAdvice.value = {
    runId: run.id,
    actionIndex: index,
    action: run.plan.actions[index]!,
  };
  stage.value = "建议反馈";
  savedAdvice.value = "";
  savedRecordPlot.value = null;
  occurredAt.value = localNow();
  openNotebook();
}
const notebook = ref<HTMLElement>();
const editingField = ref(false),
  confirmCropChange = ref(false),
  correcting = ref<number | null>(null),
  correction = ref("");
function openNotebook() {
  if (notebook.value) {
    if (notebook.value instanceof HTMLDetailsElement)
      notebook.value.open = true;
    notebook.value.scrollIntoView({ block: "center" });
    notebook.value
      .querySelector<HTMLTextAreaElement>("textarea")
      ?.focus({ preventScroll: true });
  }
}
defineExpose({ open: openNotebook, openForAdvice, refreshHistory });
const farm = useFarmStore(),
  user = useUserStore();
const records = ref<
  {
    recordId: number;
    cropId?: number | null;
    stage: string;
    description: string;
    recordTime: string;
    operator: string;
    image?: string;
  }[]
>([]);
const stage = ref("日常观察"),
  description = ref(""),
  error = ref(""),
  message = ref(""),
  busy = ref(false);
const filter = ref("all"),
  visibleCount = ref(20);
const historyScope = ref("current");
const cycleBoundary = computed(() =>
  Math.max(
    0,
    ...records.value
      .filter(
        (r) =>
          ["本茬开始", "本茬结束"].includes(r.stage) ||
          (r.stage === "地块条件更新" &&
            r.description.includes("作物登记变更后重置")),
      )
      .map((r) => r.recordId),
  ),
);
const filteredRecords = computed(() =>
  [...records.value]
    .sort(
      (a, b) =>
        new Date(b.recordTime).getTime() - new Date(a.recordTime).getTime() ||
        b.recordId - a.recordId,
    )
    .filter(
      (r) =>
        (historyScope.value === "all" ||
          ((r.cropId === undefined || r.cropId === farm.selected?.cropId) &&
            r.recordId >= cycleBoundary.value)) &&
        (filter.value === "all" ||
          (filter.value === "conditions"
            ? r.stage === "地块条件更新"
            : filter.value === "correction"
              ? r.stage === "记录更正"
              : r.stage !== "地块条件更新" && r.stage !== "记录更正")),
    ),
);
function correctionFor(r: { recordId?: number }) {
  return records.value
    .filter(
      (item) =>
        item.stage === "记录更正" &&
        item.description.startsWith(`更正记录 #${r.recordId}（原记录保留）：`),
    )
    .sort((a, b) => b.recordId - a.recordId)[0];
}
function describeRecord(r: {
  recordId?: number;
  stage: string;
  description: string;
}) {
  const corrected = correctionFor(r);
  if (corrected)
    return (
      "已更正：" +
      corrected.description.replace(/^更正记录 #\d+（原记录保留）：/, "")
    );
  if (r.stage !== "地块条件更新") return r.description;
  try {
    const data = JSON.parse(r.description);
    return [
      ["地区", data.region],
      ["方式", data.growingMethod],
      ["生育期", data.growthStage],
      ["水源", data.waterSource],
      ["播种/移栽日期", data.sowingDate],
      ["品种", data.variety],
    ]
      .map(([key, value]) => `${key}：${value || "未填写"}`)
      .join("；");
  } catch {
    return "条件记录格式无法解析，请重新核对田块条件。";
  }
}
function relatedRun(description: string) {
  return description.match(/^\[关联建议任务 ([a-f0-9-]{36})，/)?.[1];
}
async function refreshHistory() {
  const id = farm.selectedId,
    v = version;
  if (id == null) return;
  try {
    const data = await http.get<typeof records.value>(
      `/web/ai/fields/${id}/records`,
    );
    if (v === version && id === farm.selectedId) records.value = data || [];
  } catch (e) {
    if (v === version) error.value = (e as Error).message;
  }
}
const name = ref(""),
  soil = ref(""),
  area = ref(1),
  crop = ref("");
let version = 0;
watch(() => [farm.selectedId, user.farmer?.farmerId], load, {
  immediate: true,
});
async function load() {
  assistance.value = [];
  void refreshAssistance();
  recordFeedback.reset();
  requestInspection.value = false;
  savedRecordPlot.value = null;
  occurredAt.value = localNow();
  finishNote.value = "";
  const v = ++version;
  records.value = [];
  error.value = "";
  message.value = "";
  description.value = "";
  filter.value = "all";
  historyScope.value = "current";
  visibleCount.value = 20;
  linkedAdvice.value = null;
  savedAdvice.value = "";
  correcting.value = null;
  correction.value = "";
  editingField.value = false;
  confirmCropChange.value = false;
  name.value = "";
  soil.value = "";
  crop.value = "";
  area.value = 1;
  if (!user.farmer || farm.selectedId == null) return;
  try {
    const data = await http.get<typeof records.value>(
      `/web/ai/fields/${farm.selectedId}/records`,
    );
    if (v === version) records.value = data || [];
  } catch (e) {
    if (v === version) error.value = (e as Error).message;
  }
}
async function saveRecord() {
  const id = farm.selectedId;
  if (id == null || busy.value || props.disabled) return;
  busy.value = true;
  error.value = "";
  message.value = "";
  try {
    const related = linkedAdvice.value?.runId;
    const inspection = requestInspection.value;
    await http.post(`/web/ai/fields/${id}/records`, {
      stage: stage.value,
      description: description.value,
      sourceRunId: linkedAdvice.value?.runId,
      actionIndex: linkedAdvice.value?.actionIndex,
      occurredAt: new Date(occurredAt.value).getTime(),
      requestInspection: inspection,
    });
    if (id === farm.selectedId) {
      await load();
      savedAdvice.value = related || "";
      message.value = inspection
        ? "记录已保存，人工协助请求已提交；不承诺上门或响应时限"
        : related
          ? "已保存，可请助手复查"
          : "农事记录已保存";
      requestInspection.value = false;
      recordFeedback.success();
      savedRecordPlot.value = id;
    }
  } catch (e) {
    error.value = (e as Error).message;
  } finally {
    busy.value = false;
  }
}
async function createField() {
  if (busy.value || props.disabled) return;
  busy.value = true;
  error.value = "";
  message.value = "";
  try {
    const selected = farm.selectedId;
    const wasEditing = editingField.value;
    const response = await http.post<number>(
      wasEditing ? `/web/ai/fields/${selected}` : "/web/ai/fields",
      {
        name: name.value,
        soil: soil.value,
        area: area.value,
        cropId: crop.value ? Number(crop.value) : null,
        confirmCropChange: confirmCropChange.value,
      },
    );
    const id = wasEditing ? selected! : response;
    await farm.load();
    await farm.select(id);
    if (props.standalone) editField();
    else {
      name.value = "";
      soil.value = "";
    }
    message.value = wasEditing
      ? "地块信息已更新，旧任务保留原分析。"
      : "地块已登记，可填写农事记录或开始提问。";
    emit("field-saved", id);
  } catch (e) {
    error.value = (e as Error).message;
  } finally {
    busy.value = false;
  }
}
function editField() {
  if (!farm.selected) return;
  editingField.value = true;
  name.value = farm.selected.plotCode;
  soil.value = farm.selected.soilType;
  area.value = Number(farm.selected.plotArea);
  crop.value = farm.selected.cropId ? String(farm.selected.cropId) : "";
  confirmCropChange.value = false;
}
watch(
  [() => props.section, () => props.createNew, () => farm.selectedId],
  () => {
    if (!props.standalone || props.section !== "profile") return;
    if (props.createNew || !farm.selected) {
      editingField.value = false;
      name.value = "";
      soil.value = "";
      area.value = 1;
      crop.value = "";
    } else if (!editingField.value) editField();
  },
  { immediate: true },
);
async function saveCorrection() {
  if (
    busy.value ||
    props.disabled ||
    correcting.value == null ||
    farm.selectedId == null
  )
    return;
  busy.value = true;
  error.value = "";
  try {
    await http.post(
      `/web/ai/fields/${farm.selectedId}/records/${correcting.value}/correction`,
      { description: correction.value },
    );
    await load();
    message.value = "已追加更正说明，原记录未删除。";
  } catch (e) {
    error.value = (e as Error).message;
  } finally {
    busy.value = false;
  }
}
</script>
<template>
  <component
    :is="props.standalone ? 'section' : 'details'"
    ref="notebook"
    class="farmer-notebook"
    :class="{ 'standalone-notebook': props.standalone }"
  >
    <summary v-if="!props.standalone">我的地块与农事记录</summary>
    <p v-if="!user.farmer">登录后可登记自己的地块和日常农事。</p>
    <template v-else>
      <p v-if="error" class="error-banner" role="alert">{{ error }}</p>
      <p v-if="message" role="status">{{ message }}</p>
      <router-link
        v-if="
          assistance.length && props.standalone && props.section !== 'history'
        "
        class="text-link"
        :to="{
          path: '/fields',
          query: { plot: String(farm.selectedId), tab: 'history' },
        }"
        >查看人工协助进度与回复 →</router-link
      >
      <FieldConditionsForm
        v-if="farm.selectedId != null && !props.createNew"
        v-show="!props.standalone || props.section === 'profile'"
        :key="`${user.farmer.farmerId}-${farm.selectedId}-${farm.selected?.cropId ?? 'idle'}`"
        :plot-id="farm.selectedId"
        :disabled="props.disabled"
        :expanded="false"
        @saved="refreshHistory"
      />
      <button
        v-if="savedAdvice"
        type="button"
        class="button secondary"
        :disabled="props.disabled"
        @click="emit('continue', savedAdvice)"
      >
        请助手复查
      </button>
      <button
        v-else-if="savedRecordPlot != null"
        class="button secondary"
        type="button"
        @click="askFromRecord"
      >
        结合记录问助手
      </button>
      <details
        v-if="
          props.standalone &&
          props.section === 'profile' &&
          farm.selected?.plotStatus === 1
        "
        class="cycle-controls"
      >
        <summary>结束本茬种植</summary>
        <p>确认作物已收获或移除。历史保留，田块恢复休耕。</p>
        <label
          >结束说明<input
            v-model="finishNote"
            maxlength="200"
            placeholder="例如：玉米已收获，地块清理完成"
            :disabled="busy"
        /></label>
        <button
          class="button secondary"
          type="button"
          :disabled="busy || !finishNote.trim()"
          @click="finishCycle"
        >
          确认已结束，恢复休耕
        </button>
      </details>
      <form
        v-if="
          farm.selected && (!props.standalone || props.section === 'record')
        "
        @submit.prevent="saveRecord"
      >
        <h4>记一笔 · {{ farm.selected.plotCode }}</h4>
        <label
          >实际发生时间<input
            v-model="occurredAt"
            type="datetime-local"
            required
            :max="localNow()"
            :disabled="busy || props.disabled"
        /></label>
        <aside v-if="linkedAdvice" class="linked-advice">
          <b>关联建议 · 第{{ linkedAdvice.actionIndex + 1 }}步</b>
          <p>{{ linkedAdvice.action }}</p>
          <p>
            请填写实际观察、做了什么或尚未执行的原因。建议不会自动算作已完成。
          </p>
          <button type="button" class="text-link" @click="linkedAdvice = null">
            取消关联
          </button>
        </aside>
        <label
          >记录类型<select v-model="stage" :disabled="busy || props.disabled">
            <option
              v-for="s in [
                '日常观察',
                '建议反馈',
                '浇水记录',
                '施肥记录',
                '播种移栽',
                '生长阶段',
                '其他',
              ]"
              :key="s"
            >
              {{ s }}
            </option>
          </select></label
        >
        <label
          >实际发生的情况<textarea
            v-model="description"
            required
            :maxlength="
              linkedAdvice
                ? Math.max(100, 850 - linkedAdvice.action.length)
                : 1000
            "
            rows="3"
            placeholder="例如：今天上午浇水，傍晚发现下部叶片发黄。请写明实际日期、操作和观察；尚未做的事不要写成已完成。"
            :disabled="busy || props.disabled"
          />
        </label>
        <label>
          <span
            ><input
              v-model="requestInspection"
              type="checkbox"
              :disabled="busy || props.disabled"
            />
            请求人工协助（站内回复，不承诺上门）</span
          >
        </label>
        <button
          class="button primary"
          :disabled="busy || props.disabled || !description.trim()"
        >
          {{
            busy
              ? "保存中…"
              : recordFeedback.succeeded.value
                ? "✓ 已保存"
                : "保存农事记录"
          }}
        </button>
      </form>
      <details
        v-if="
          farm.selected && (!props.standalone || props.section === 'history')
        "
        :open="props.standalone"
        class="notebook-history"
      >
        <summary>查看已填写记录（{{ records.length }}）</summary>
        <details class="assistance-history">
          <summary>人工协助进度（{{ assistance.length }}）</summary>
          <button type="button" class="text-link" @click="refreshAssistance">
            刷新进度
          </button>
          <p v-if="assistanceError" role="status">{{ assistanceError }}</p>
          <p v-if="!assistance.length && !assistanceError">
            暂无协助请求。仅站内回复，不承诺上门或响应时限。
          </p>
          <article
            v-for="request in assistance.slice(0, 10)"
            :key="request.orderId"
          >
            <b
              >#{{ request.orderId }} ·
              {{
                ["待回复", "跟进中", "本次协助结束", "已取消"][
                  request.orderStatus
                ] || "待核实"
              }}</b
            >
            <p>{{ request.remark }}</p>
            <p>回复：{{ request.dealRemark || "尚无回复" }}</p>
            <small v-if="request.dealTime">{{
              formatDate(request.dealTime)
            }}</small>
            <small v-if="request.orderStatus === 2"
              >协助结束不代表作物已经恢复，请记录实际变化。</small
            >
          </article>
        </details>
        <label
          >种植范围<select v-model="historyScope" @change="visibleCount = 20">
            <option value="current">当前这一茬</option>
            <option value="all">全部历史种植</option>
          </select></label
        >
        <small
          v-if="!cycleBoundary && records.length && historyScope === 'current'"
          >旧记录未分茬，请核对实际日期。</small
        >
        <label
          >筛选农事时间线<select
            aria-label="筛选农事时间线"
            v-model="filter"
            @change="visibleCount = 20"
          >
            <option value="all">全部记录</option>
            <option value="actual">实际自报与历史登记</option>
            <option value="conditions">田块条件更新</option>
            <option value="correction">更正说明</option>
          </select></label
        >
        <p v-if="!records.length">
          尚无记录，可以先补充最近一次浇水、施肥或长势观察。
        </p>
        <article
          v-for="r in filteredRecords.slice(0, visibleCount)"
          :key="r.recordId"
          class="notebook-event"
          :data-kind="
            r.stage.includes('更正')
              ? 'correction'
              : r.stage.includes('浇水')
                ? 'water'
                : r.stage.includes('施肥')
                  ? 'feeding'
                  : r.stage.includes('茬') || r.stage === '播种移栽'
                    ? 'cycle'
                    : 'note'
          "
        >
          <header class="notebook-event-heading">
            <b>{{ r.stage }}</b
            ><small
              >{{ formatDate(r.recordTime) }} ·
              {{
                r.operator?.startsWith("农户自报") ? "农户自报" : "历史登记"
              }}</small
            >
          </header>
          <p>{{ describeRecord(r) }}</p>
          <RecordPhoto v-if="r.image" :src="r.image" />
          <details v-if="correctionFor(r)">
            <summary>查看更正前原文</summary>
            <p>{{ r.description }}</p>
          </details>
          <small v-if="r.stage === '建议反馈'"
            >这是自报反馈，关联建议不等于已经执行。</small
          >
          <button
            v-if="relatedRun(r.description)"
            class="text-link"
            :disabled="props.disabled"
            @click="emit('continue', relatedRun(r.description)!)"
          >
            查看关联建议并继续提问
          </button>
          <button
            v-if="
              r.stage !== '地块条件更新' &&
              !['记录更正', '本茬开始', '本茬结束'].includes(r.stage) &&
              r.operator === '农户自报#' + user.farmer.farmerId
            "
            class="text-link"
            :disabled="busy || props.disabled"
            @click="
              correcting = r.recordId;
              correction = '';
            "
          >
            补充更正
          </button>
          <form
            v-if="correcting === r.recordId"
            @submit.prevent="saveCorrection"
          >
            <label
              >更正说明<textarea
                v-model="correction"
                required
                maxlength="900"
                rows="3"
              /></label
            ><small>追加更正说明，保留原记录和旧分析。</small
            ><button class="button primary" :disabled="busy || props.disabled">
              保存更正说明</button
            ><button type="button" @click="correcting = null">取消更正</button>
          </form>
        </article>
        <p v-if="records.length && !filteredRecords.length">
          这个分类暂无记录。
        </p>
        <button
          v-if="filteredRecords.length > visibleCount"
          class="text-link"
          @click="visibleCount += 20"
        >
          再看20条记录
        </button>
      </details>
      <details
        v-if="!props.standalone || props.section === 'profile'"
        :open="props.standalone"
      >
        <summary>登记或更正地块资料</summary>
        <button
          v-if="!props.standalone && farm.selected && !editingField"
          class="text-link"
          :disabled="busy || props.disabled"
          @click="editField"
        >
          更正当前地块
        </button>
        <form @submit.prevent="createField">
          <label>地块名称<input v-model="name" required maxlength="40" /></label
          ><label
            >面积（亩）<input
              v-model.number="area"
              required
              type="number"
              min="0.01"
              step="0.01" /></label
          ><label
            >土壤类型<input
              v-model="soil"
              required
              maxlength="40"
              placeholder="不清楚可填写：待确认" /></label
          ><label
            >当前作物<select v-model="crop">
              <option value="">休耕，尚未种植</option>
              <option
                v-for="c in farm.crops.filter(
                  (c) =>
                    /番茄|西红柿|小麦|玉米/.test(c.cropName) ||
                    String(c.cropId) === crop,
                )"
                :key="c.cropId"
                :value="String(c.cropId)"
              >
                {{ c.cropName }}
              </option>
            </select></label
          ><label
            v-if="
              editingField &&
              (farm.selected?.cropId || '') != (Number(crop) || '')
            "
            ><input
              type="checkbox"
              v-model="confirmCropChange"
              required
            />确认变更作物；旧作物任务需重新分析</label
          ><button class="button primary" :disabled="busy || props.disabled">
            {{ editingField ? "保存地块更正" : "保存地块" }}
          </button>
          <button
            v-if="editingField && !props.standalone"
            type="button"
            @click="
              editingField = false;
              name = '';
              soil = '';
              crop = '';
              area = 1;
            "
          >
            改为登记新地块
          </button>
        </form>
      </details>
    </template>
  </component>
</template>
<style scoped>
.farmer-notebook {
  padding: 16px;
  margin: 14px 0;
  border: 1px solid #d9e5d6;
  border-radius: 10px;
  background: #f8fbf5;
  font-size: 12px;
}
.standalone-notebook {
  display: flex;
  flex-direction: column;
  font-size: 15px;
  margin: 0;
  padding: 24px;
  background: #fffdf8;
  border-radius: 16px;
}
.standalone-notebook p {
  font-size: 13px;
}
.standalone-notebook small {
  font-size: 12px;
}
.standalone-notebook form {
  gap: 16px;
}
.standalone-notebook input,
.standalone-notebook textarea,
.standalone-notebook select {
  padding: 12px;
  font-size: 15px;
}
.standalone-notebook input[type="checkbox"] {
  width: auto;
}
.standalone-notebook article {
  padding: 18px 0;
}
.standalone-notebook > .field-conditions {
  order: 2;
}
.standalone-notebook > details:not(.field-conditions) {
  order: 1;
}
@media (max-width: 600px) {
  .standalone-notebook {
    display: flex;
    flex-direction: column;
    padding: 16px;
  }
}
summary {
  cursor: pointer;
  font-weight: 600;
  padding: 6px 0;
}
p {
  font-size: 11px;
  line-height: 1.8;
  color: #6f806c;
}
form {
  display: grid;
  gap: 10px;
  margin: 12px 0;
}
label {
  display: grid;
  gap: 6px;
}
input,
textarea,
select {
  width: 100%;
  box-sizing: border-box;
  padding: 9px;
  border: 1px solid #d5dfd0;
  border-radius: 6px;
  background: white;
  font: inherit;
}
article {
  padding: 10px 0;
  border-bottom: 1px solid #dfe7d9;
}
small {
  display: block;
  margin-top: 5px;
  font-size: 10px;
  color: #7a8b78;
}
</style>
