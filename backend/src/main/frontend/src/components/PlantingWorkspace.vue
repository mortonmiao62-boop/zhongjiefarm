<script setup lang="ts">
import {
  computed,
  reactive,
  ref,
  watch,
  onBeforeUnmount,
  onActivated,
  onDeactivated,
} from "vue";
import { useRoute, useRouter } from "vue-router";
import { useFarmStore } from "../stores/farm";
import { useUserStore } from "../stores/user";
import {
  runs,
  observeRun,
  isRunning,
  statusName,
  type AgentRun,
  type PlantingConditions,
} from "../api/runs";
import AgentRunCard from "./AgentRunCard.vue";
const emit = defineEmits<{ (e: "login"): void }>();
const route = useRoute(),
  router = useRouter(),
  farm = useFarmStore(),
  user = useUserStore();
const target = ref("virtual"),
  question = ref("结合我的条件比较适合种植的候选作物，说明风险与依据。");
const conditions = reactive<PlantingConditions>({
  region: "",
  season: "",
  area: 1,
  soil: "",
  irrigation: "",
  previousCrop: "",
  goal: "",
});
const current = ref<AgentRun | null>(null),
  history = ref<AgentRun[]>([]),
  busy = ref(false),
  error = ref(""),
  editing = ref(true),
  stopping = ref(false);
const idlePlots = computed(() => farm.plots.filter((p) => p.plotStatus === 0));
const working = computed(() => busy.value || isRunning(current.value));
const planningSteps = [
  ["region", "地区（市 / 县）", "例如：山东省寿光市", 100],
  ["season", "计划种植时间与设施", "例如：2027 年春季，露地", 100],
  ["soil", "土壤情况", "例如：壤土，排水较好；未知请如实写明", 200],
  ["irrigation", "灌溉条件", "例如：有水源，可滴灌", 200],
  ["previousCrop", "上一茬作物", "例如：小麦；无记录请填写未知", 100],
  ["goal", "种植目标", "例如：家庭采摘，重视易管理", 200],
] as const;
let version = 0,
  timer: ReturnType<typeof setTimeout> | undefined,
  visible = true;
let closeStream: (() => void) | undefined;
let streamFailedFor = "";
function disconnectStream() {
  closeStream?.();
  closeStream = undefined;
}
watch(
  () => [current.value?.id, isRunning(current.value)] as const,
  ([id, running]) => {
    disconnectStream();
    if (!id || !running || !visible || streamFailedFor === id) return;
    stop();
    closeStream = observeRun(
      id,
      (r) => {
        if (current.value?.id !== id || !visible) return;
        current.value = r;
        if (!isRunning(r)) {
          stopping.value = false;
          void loadHistory();
        }
      },
      () => {
        disconnectStream();
        streamFailedFor = id;
        if (current.value?.id === id) schedule();
      },
    );
  },
);
function stop() {
  if (timer) clearTimeout(timer);
  timer = undefined;
}
async function loadHistory() {
  if (!user.farmer) return;
  const v = version;
  try {
    const data = await runs.list();
    if (v === version)
      history.value = data.filter((r) => r.mode === "planting");
  } catch (e) {
    if (v === version) error.value = (e as Error).message;
  }
}
function schedule() {
  stop();
  if (visible && !closeStream && isRunning(current.value))
    timer = setTimeout(poll, 1200);
}
async function poll() {
  if (!current.value) return;
  const v = version,
    id = current.value.id;
  try {
    const r = await runs.get(id);
    if (v !== version || current.value?.id !== id) return;
    current.value = r;
    error.value = "";
    if (!isRunning(r)) {
      stopping.value = false;
      void loadHistory();
    }
  } catch (e) {
    if (v === version)
      error.value = (e as Error).message + "；任务保存在服务端，可从历史恢复。";
  }
  if (v === version) schedule();
}
function restore(r: AgentRun) {
  current.value = r;
  target.value = r.plotId == null ? "virtual" : String(r.plotId);
  if (r.plantingConditions) Object.assign(conditions, r.plantingConditions);
  question.value = r.question;
  editing.value = route.query.edit === "1";
  stopping.value = false;
  schedule();
}
async function selectRun(id: string) {
  const v = ++version;
  stop();
  busy.value = true;
  error.value = "";
  try {
    const r = await runs.get(id);
    if (v !== version) return;
    if (r.mode !== "planting") throw new Error("该任务不是种植规划");
    restore(r);
    void router.replace({
      path: "/assistant",
      query: { mode: "planting", run: id },
    });
  } catch (e) {
    if (v === version) error.value = (e as Error).message;
  } finally {
    if (v === version) busy.value = false;
  }
}
watch(
  () => user.farmer?.farmerId,
  (id, old) => {
    ++version;
    stop();
    current.value = null;
    history.value = [];
    busy.value = false;
    stopping.value = false;
    error.value = "";
    editing.value = true;
    if (old) {
      Object.assign(conditions, {
        region: "",
        season: "",
        area: 1,
        soil: "",
        irrigation: "",
        previousCrop: "",
        goal: "",
      });
      target.value = "virtual";
    }
    if (id) {
      void loadHistory();
      if (typeof route.query.run === "string") void selectRun(route.query.run);
      else if (typeof route.query.target === "string")
        target.value = route.query.target;
    }
  },
  { immediate: true },
);
watch(
  () => route.query.run,
  (id) => {
    if (typeof id === "string" && user.farmer && current.value?.id !== id)
      void selectRun(id);
  },
);
watch(
  () => route.query.target,
  (id) => {
    if (
      !working.value &&
      typeof id === "string" &&
      route.path === "/assistant" &&
      route.query.mode === "planting"
    ) {
      ++version;
      stop();
      current.value = null;
      editing.value = true;
      error.value = "";
      Object.assign(conditions, {
        region: "",
        season: "",
        area: 1,
        soil: "",
        irrigation: "",
        previousCrop: "",
        goal: "",
      });
      target.value = id;
      targetChanged();
      void loadHistory();
    }
  },
  { immediate: true },
);
function targetChanged() {
  const p = idlePlots.value.find((p) => String(p.plotId) === target.value);
  if (p) {
    conditions.area = Number(p.plotArea);
    conditions.soil = p.soilType || "";
  }
}
watch([target, () => idlePlots.value.map((p) => p.plotId).join("|")], () => {
  if (!current.value) targetChanged();
});
async function start(answers?: Record<string, string>) {
  if (working.value) return;
  if (!user.farmer) {
    emit("login");
    return;
  }
  const plotId = target.value === "virtual" ? null : Number(target.value);
  if (plotId != null && !idlePlots.value.some((p) => p.plotId === plotId)) {
    error.value = "请选择当前账号的休耕地，或改用示意预留地。";
    return;
  }
  const v = version,
    previousRunId =
      current.value?.plotId === plotId ? current.value?.id : undefined;
  busy.value = true;
  error.value = "";
  stop();
  try {
    const r = await runs.start({
      question: question.value.trim() || "请比较适合本地条件的候选作物。",
      mode: "planting",
      plotId,
      plantingConditions: { ...conditions },
      previousRunId,
      answers,
    });
    if (v !== version) return;
    current.value = r;
    editing.value = false;
    stopping.value = false;
    void router.replace({
      path: "/assistant",
      query: { mode: "planting", run: r.id },
    });
    schedule();
    void loadHistory();
  } catch (e) {
    if (v === version) error.value = (e as Error).message;
  } finally {
    if (v === version) busy.value = false;
  }
}
async function cancel() {
  if (!current.value || busy.value) return;
  const v = version;
  busy.value = true;
  try {
    const r = await runs.cancel(current.value.id);
    if (v === version) {
      current.value = r;
      stopping.value = isRunning(r);
      schedule();
      void loadHistory();
    }
  } catch (e) {
    if (v === version) error.value = (e as Error).message;
  } finally {
    if (v === version) busy.value = false;
  }
}
function answerQuestions(answers: Record<string, string>) {
  if (working.value || !current.value) return;
  for (const q of current.value.followUps || [])
    if (q.field && answers[q.id]) conditions[q.field] = answers[q.id];
  void start(answers);
}
function saved(r: AgentRun) {
  current.value = r;
  void loadHistory();
}
function reset() {
  if (working.value) return;
  ++version;
  stop();
  current.value = null;
  editing.value = true;
  error.value = "";
  stopping.value = false;
  void router.replace({
    path: "/assistant",
    query: { mode: "planting", target: target.value },
  });
  void loadHistory();
}
watch(
  () => route.query.edit,
  (value) => {
    if (value === "1" && !working.value) editing.value = true;
  },
);
onActivated(() => {
  if (route.query.edit === "1" && !isRunning(current.value))
    editing.value = true;
  visible = true;
  schedule();
  void loadHistory();
  if (user.farmer) void farm.load();
});
onDeactivated(() => {
  disconnectStream();
  visible = false;
  stop();
});
onBeforeUnmount(() => {
  ++version;
  disconnectStream();
  visible = false;
  stop();
});
</script>
<template>
  <div class="agent-page planting-page page-enter">
    <section class="agent-toolbar">
      <div>
        <span class="eyebrow">FROM AN EMPTY FIELD TO A PLAN</span>
        <h1>下一季，种些什么？<span class="small-ai-badge">AGENT</span></h1>
      </div>
      <div class="planning-toolbar-actions">
        <button class="button secondary" :disabled="working" @click="reset">
          新建规划</button
        ><router-link class="text-link" to="/">返回农场 ↗</router-link>
      </div>
    </section>
    <div class="agent-layout agent-v1 planting-layout">
      <div class="conversation">
        <form v-if="editing" class="planting-form" @submit.prevent="start()">
          <span class="eyebrow">01 / TELL US ABOUT THE LAND</span>
          <h2>先了解土地，再比较作物。</h2>
          <p>填写已知条件。未知信息可以写“未知”，助手会说明还需核实的内容。</p>
          <label class="planting-target"
            >规划哪块地<select
              v-model="target"
              aria-label="规划哪块地"
              :disabled="working || farm.loading"
              @change="targetChanged"
            >
              <option value="virtual">示意预留地（不绑定真实地块）</option>
              <option
                v-for="p in idlePlots"
                :key="p.plotId"
                :value="String(p.plotId)"
              >
                {{ p.plotCode }} · 休耕地
              </option>
            </select></label
          >
          <p class="planning-scope">
            {{
              target === "virtual"
                ? "这块地仅用于方案探索，不会借用当前选中地块的数据。"
                : "使用当前账号的休耕地登记，确认时会再次检查归属和状态。"
            }}
          </p>
          <div class="planting-input-grid">
            <label
              v-for="[key, label, placeholder, max] in planningSteps"
              :key="key"
              >{{ label
              }}<input
                v-model="conditions[key]"
                required
                :maxlength="max"
                :placeholder="placeholder"
                :disabled="working" /></label
            ><label
              >规划面积（亩）<input
                v-model.number="conditions.area"
                required
                type="number"
                min="0.0001"
                max="1000000"
                step="0.0001"
                :disabled="working"
            /></label>
          </div>
          <label class="plan-remark"
            >希望助手重点比较什么？<textarea
              v-model="question"
              maxlength="4000"
              rows="2"
              :disabled="working"
            />
          </label>
          <button class="button primary" :disabled="working || farm.loading">
            {{
              busy
                ? "正在提交…"
                : user.farmer
                  ? "让 Agent 比较候选作物"
                  : "登录并开始规划"
            }}
          </button>
          <p class="planning-scope">
            当前可比较番茄、小麦、玉米目录中的候选。目录参数与文献依据会分别展示，不保证产量或收益。
          </p>
        </form>
        <template v-if="current"
          ><AgentRunCard
            :run="current"
            :busy="busy || stopping"
            @saved="saved"
            @cancel="cancel"
            @answer="answerQuestions"
          />
          <div v-if="!isRunning(current)" class="planning-refine">
            <button class="button secondary" @click="editing = !editing">
              {{ editing ? "收起条件表" : "补充条件 / 重新比较" }}</button
            ><router-link
              class="text-link"
              :to="{
                path: '/',
                query: current.planting?.candidates[0]
                  ? {
                      previewRun: current.id,
                      crop: String(
                        current.planting.selectedCropId ??
                          current.planting.candidates[0].cropId,
                      ),
                    }
                  : {},
              }"
              >回到农场 ↗</router-link
            >
          </div></template
        >
        <p v-if="stopping" class="planning-scope" role="status">
          已请求停止，等待当前模型请求返回。
        </p>
        <p v-if="error" class="error-banner" role="alert">{{ error }}</p>
      </div>
      <aside class="context-panel">
        <span class="eyebrow">HOW IT WORKS</span>
        <h3>从条件到可视化规划</h3>
        <ol class="planning-help">
          <li>读取你填写的条件与作物目录</li>
          <li>比较候选的适用前提、风险和依据</li>
          <li>点击候选卡片，去农场查看 3D 外观</li>
          <li>选定后保存规划备忘，之后可从历史恢复</li>
        </ol>
        <div class="context-divider"></div>
        <span class="eyebrow">PLANNING HISTORY</span>
        <h3>最近的种植规划</h3>
        <p v-if="!history.length" class="small-label">
          {{
            user.farmer ? "完成分析后会保存在这里。" : "登录后查看自己的规划。"
          }}
        </p>
        <div class="run-history">
          <button
            v-for="r in history"
            :key="r.id"
            :disabled="working"
            :class="{ selected: current?.id === r.id }"
            @click="selectRun(r.id)"
          >
            <b>{{ r.question }}</b
            ><small>{{ r.plotCode }} · {{ statusName(r.status) }}</small>
          </button>
        </div>
        <div class="context-divider"></div>
        <router-link class="text-link" to="/assistant"
          >查看作物异常与巡查助手 ↗</router-link
        >
        <p class="planning-scope">
          保存规划不会修改作物登记或执行田间作业。预览仅表达作物外观，不是密度、产量或收益模拟。
        </p>
      </aside>
    </div>
  </div>
</template>
<style>
.planting-form {
  padding: 28px;
}
.planting-form h2 {
  font: 26px var(--serif);
  color: #594273;
  margin: 10px 0;
}
.planting-form > p {
  font-size: 12px;
  color: #81718d;
  margin-bottom: 20px;
}
.planting-target,
.planting-input-grid label {
  display: grid;
  gap: 7px;
  font-size: 12px;
  color: #665278;
}
.planting-target select,
.planting-input-grid input {
  width: 100%;
  min-width: 0;
  padding: 11px 12px;
  background: #fff;
  border: 1px solid #dbd0e9;
  border-radius: 7px;
  color: #51445e;
  font: inherit;
}
.planting-input-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 17px;
  margin-top: 20px;
}
.planting-target select {
  background: #f6f1fc;
}
.planting-form .planning-scope,
.planning-scope {
  font-size: 11px;
  line-height: 1.8;
  color: #8b7e97;
  margin-top: 12px;
}
.planning-toolbar-actions {
  display: flex;
  align-items: center;
  gap: 18px;
}
.planning-toolbar-actions > .text-link {
  font-size: 12px;
}
.planning-help {
  padding-left: 17px;
  font-size: 12px;
  line-height: 2;
  color: #80718c;
}
.planning-refine {
  padding: 18px 28px;
  display: flex;
  gap: 18px;
  align-items: center;
  border-top: 1px solid #e6deed;
  font-size: 12px;
}
.planting-layout > .conversation > .error-banner {
  margin: 15px 25px;
}
.planting-page .agent-toolbar h1 {
  font-size: 26px;
}
.planting-page .run-card {
  padding: 26px;
}
@media (max-width: 600px) {
  .planting-input-grid {
    grid-template-columns: 1fr;
    gap: 14px;
  }
  .planting-form {
    padding: 22px 18px;
  }
  .planning-toolbar-actions {
    gap: 9px;
    flex-wrap: wrap;
  }
  .planting-page .agent-toolbar {
    gap: 15px;
    flex-wrap: wrap;
  }
  .planting-page .agent-toolbar h1 {
    font-size: 22px;
  }
  .planting-page .run-card {
    padding: 20px 16px;
  }
  .planning-refine {
    padding: 16px;
    flex-wrap: wrap;
  }
}
</style>
