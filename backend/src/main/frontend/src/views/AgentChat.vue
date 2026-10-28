<script setup lang="ts">
import {
  computed,
  onBeforeUnmount,
  onActivated,
  onDeactivated,
  ref,
  watch,
} from "vue";
import { useRoute, useRouter } from "vue-router";
import {
  runs,
  observeRun,
  isRunning,
  statusName,
  type AgentRun,
} from "../api/runs";
import { useFarmStore } from "../stores/farm";
import { useUserStore } from "../stores/user";
import { useAgentDraft } from "../stores/agentDraft";
import AgentRunCard from "../components/AgentRunCard.vue";
import ImageUpload from "../components/ImageUpload.vue";
import Icon from "../components/Icon.vue";
import PlantingWorkspace from "../components/PlantingWorkspace.vue";
function openFields(tab: "profile" | "record") {
  if (!user.farmer) {
    emit("login");
    return;
  }
  void router.push({
    path: "/fields",
    query: {
      ...(farm.selectedId != null ? { plot: String(farm.selectedId) } : {}),
      tab,
    },
  });
}
function recordToday() {
  openFields("record");
}
function recordAction(index: number) {
  if (current.value?.plotId != null)
    void router.push({
      path: "/fields",
      query: {
        plot: String(current.value.plotId),
        tab: "record",
        run: current.value.id,
        action: String(index),
      },
    });
}
const emit = defineEmits<{ (e: "login"): void }>();
const farm = useFarmStore(),
  user = useUserStore(),
  draft = useAgentDraft(),
  route = useRoute(),
  router = useRouter();
const input = ref(""),
  error = ref(""),
  current = ref<AgentRun | null>(null),
  history = ref<AgentRun[]>([]);
const busy = ref(false),
  showUpload = ref(false),
  cancelRequested = ref(false);
const recoveryNotice = ref("");
const lastPhoto = ref<{ runId: string; image: string } | null>(null);
const working = computed(() => busy.value || isRunning(current.value));
watch(
  [() => route.path, () => route.query.fromRecord, () => current.value?.id],
  () => {
    if (
      route.path === "/assistant" &&
      route.query.fromRecord === "1" &&
      current.value?.id === route.query.run
    )
      input.value =
        "我刚补充了这条建议相关的实际情况，请读取最新农事记录，说明哪些建议需要保留或调整，以及下一步怎么做。";
  },
);
watch(
  [() => route.query.plot, () => farm.loading, () => user.farmer?.farmerId],
  () => {
    const id = Number(route.query.plot);
    if (
      route.path === "/assistant" &&
      !farm.loading &&
      !working.value &&
      user.farmer &&
      farm.plots.some((p) => p.plotId === id) &&
      farm.selectedId !== id
    )
      void farm.select(id);
  },
);
function restoreQuestion() {
  if (!current.value || working.value || current.value.mode === "review")
    return;
  input.value = current.value.question;
  draft.image =
    lastPhoto.value?.runId === current.value.id ? lastPhoto.value.image : "";
  showUpload.value = current.value.hasImage;
  recoveryNotice.value =
    current.value.hasImage && !draft.image
      ? "问题已恢复。原照片没有保存在本机，请重新添加照片后发送；原任务与已获取的证据仍保留。"
      : "问题已恢复，请检查内容后发送。原任务与已获取的证据仍保留。";
}
let version = 0,
  timer: ReturnType<typeof setTimeout> | undefined,
  visible = true;

const context = computed(() =>
  farm.selected
    ? `${farm.selected.plotCode} · ${farm.cropName(farm.selected.cropId)}`
    : "请先选择地块",
);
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
    stopPolling();
    closeStream = observeRun(
      id,
      (r) => {
        if (current.value?.id !== id || !visible) return;
        current.value = r;
        if (!isRunning(r)) {
          cancelRequested.value = false;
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
function stopPolling() {
  if (timer) clearTimeout(timer);
  timer = undefined;
}
async function loadHistory() {
  if (!user.farmer) return;
  const v = version;
  try {
    const list = await runs.list();
    if (v === version) history.value = list;
  } catch (e) {
    if (v === version) error.value = (e as Error).message;
  }
}
function schedule() {
  stopPolling();
  if (visible && !closeStream && isRunning(current.value))
    timer = setTimeout(poll, 1200);
}
async function poll() {
  if (!current.value) return;
  const v = version,
    id = current.value.id;
  try {
    const r = await runs.get(id);
    if (v !== version || id !== current.value?.id) return;
    current.value = r;
    error.value = "";
    if (!isRunning(r)) {
      cancelRequested.value = false;
      void loadHistory();
    }
  } catch (e) {
    if (v === version)
      error.value = `${(e as Error).message}。任务保存在后端，恢复连接后会继续读取。`;
  }
  if (v === version) schedule();
}
watch(
  () => user.farmer?.farmerId,
  (id, oldId) => {
    version++;
    stopPolling();
    current.value = null;
    history.value = [];
    busy.value = false;
    error.value = "";
    cancelRequested.value = false;
    if (oldId) {
      lastPhoto.value = null;
      recoveryNotice.value = "";
      draft.image = "";
      input.value = "";
    }
    if (id) void loadHistory();
  },
  { immediate: true },
);
watch(
  () => route.query.q,
  (q) => {
    if (typeof q === "string" && !working.value) input.value = q;
  },
  { immediate: true },
);
watch(
  () => farm.selectedId,
  (id) => {
    if (current.value && current.value.plotId !== id && !working.value) {
      version++;
      current.value = null;
    }
  },
);
onActivated(() => {
  visible = true;
  schedule();
  void loadHistory();
});
onDeactivated(() => {
  disconnectStream();
  visible = false;
  stopPolling();
});
onBeforeUnmount(() => {
  disconnectStream();
  visible = false;
  version++;
  stopPolling();
});
function reset() {
  if (working.value) return;
  version++;
  stopPolling();
  current.value = null;
  input.value = "";
  draft.image = "";
  showUpload.value = false;
  error.value = "";
  lastPhoto.value = null;
  recoveryNotice.value = "";
}
async function selectRun(r: AgentRun) {
  if (working.value) return;
  if (r.mode === "planting") {
    void router.push({
      path: "/assistant",
      query: { mode: "planting", run: r.id },
    });
    return;
  }
  const v = ++version;
  error.value = "";
  busy.value = true;
  try {
    if (r.plotId != null) await farm.select(r.plotId);
    const fresh = await runs.get(r.id);
    if (v === version) {
      current.value = fresh;
      draft.image = "";
      schedule();
    }
  } catch (e) {
    if (v === version) error.value = (e as Error).message;
  } finally {
    if (v === version) busy.value = false;
  }
}
watch(
  [() => route.query.run, () => user.farmer?.farmerId],
  async ([id, fid]) => {
    if (
      typeof id !== "string" ||
      !fid ||
      route.query.mode === "planting" ||
      current.value?.id === id ||
      working.value
    )
      return;
    const v = version;
    try {
      const r = await runs.get(id);
      if (v === version && route.query.run === id) await selectRun(r);
    } catch (e) {
      if (v === version) error.value = (e as Error).message;
    }
  },
  { immediate: true },
);
function adoptRun(run: AgentRun) {
  current.value = run;
  cancelRequested.value = false;
  void router.replace({ path: "/assistant", query: { run: run.id } });
  schedule();
  void loadHistory();
}
async function send(answers?: Record<string, string>) {
  if (!input.value.trim() || working.value) return;
  if (!user.farmer) {
    emit("login");
    return;
  }
  if (!farm.selected) {
    error.value = "请先选择自己的地块";
    return;
  }
  const v = version;
  busy.value = true;
  error.value = "";
  cancelRequested.value = false;
  try {
    const r = await runs.start({
      question: input.value.trim(),
      plotId: farm.selected.plotId,
      imageBase64: draft.image || undefined,
      previousRunId: current.value?.id,
      answers,
    });
    if (v !== version) return;
    current.value = r;
    lastPhoto.value = { runId: r.id, image: draft.image };
    recoveryNotice.value = "";
    void router.replace({ path: "/assistant", query: { run: r.id } });
    input.value = "";
    draft.image = "";
    showUpload.value = false;
    schedule();
    void loadHistory();
  } catch (e) {
    if (v === version) error.value = (e as Error).message;
  } finally {
    if (v === version) busy.value = false;
  }
}
async function action(kind: "confirm" | "cancel" | "refresh", remark = "") {
  if (!current.value || busy.value) return;
  const v = version,
    r = current.value;
  busy.value = true;
  error.value = "";
  try {
    const next =
      kind === "confirm"
        ? await runs.confirm(r.id, r.plan!.revision, remark)
        : kind === "cancel"
          ? await runs.cancel(r.id)
          : await runs.order(r.id);
    if (v !== version) return;
    current.value = next;
    cancelRequested.value = kind === "cancel" && isRunning(next);
    schedule();
    void loadHistory();
  } catch (e) {
    if (v === version) error.value = (e as Error).message;
  } finally {
    if (v === version) busy.value = false;
  }
}
function answerQuestions(answers: Record<string, string>) {
  if (working.value || !current.value) return;
  input.value = "补充现场情况，请结合上一轮问题重新判断。";
  void send(answers);
}
function enter(e: KeyboardEvent) {
  if (!e.shiftKey && !e.isComposing) {
    e.preventDefault();
    void send();
  }
}
</script>
<template>
  <PlantingWorkspace
    v-if="route.query.mode === 'planting'"
    @login="emit('login')"
  />
  <div v-else class="agent-page page-enter">
    <section class="agent-toolbar">
      <div>
        <h1>农事助手<span class="small-ai-badge">AI</span></h1>
      </div>
      <button class="button secondary" :disabled="working" @click="reset">
        <Icon name="plus" :size="16" />新对话
      </button>
    </section>
    <nav class="farmer-entry" aria-label="种植助手快捷入口">
      <button
        :disabled="working"
        @click="
          router.push({ path: '/assistant', query: { mode: 'planting' } })
        "
      >
        我想种什么 →
      </button>
      <button
        :disabled="working"
        @click="
          input = '作物长得不对劲，请帮我核对原因和今天先做什么。';
          showUpload = true;
        "
      >
        作物长得不对劲 →
      </button>
      <button :disabled="working" @click="recordToday">记录今天的农事 →</button>
    </nav>
    <div class="agent-layout agent-v1">
      <div class="conversation">
        <div class="conversation-scroll">
          <div v-if="!current" class="chat-welcome">
            <span class="assistant-emblem"
              ><Icon name="leaf" :size="37"
            /></span>
            <h2>今天想解决什么？</h2>
            <div class="question-list">
              <button
                @click="
                  input =
                    '番茄下部叶片发黄，请告诉我自己先检查哪里、怎么观察，还需要补充什么信息，并整理为我的观察清单。';
                  showUpload = true;
                "
              >
                <Icon name="camera" :size="20" /><span
                  ><b>叶片发黄，该先检查什么？</b
                  ><small>照片观察 · 农技依据 · 自己动手检查</small></span
                ><Icon name="arrow" :size="17" /></button
              ><button
                @click="
                  input =
                    '分析当前地块近24小时环境，说明数据来源和局限，是否还需要测量土壤水分？'
                "
              >
                <Icon name="drop" :size="20" /><span
                  ><b>这块田需要浇水吗？</b
                  ><small>先核实环境和土壤信息</small></span
                ><Icon name="arrow" :size="17" />
              </button>
            </div>
            <p v-if="farm.demo" class="sample-notice">
              当前为示例地块。登录后使用真实账号数据；未登录不会调用模型或创建工单。
            </p>
          </div>
          <AgentRunCard
            v-else
            :run="current"
            :busy="busy || cancelRequested"
            @confirm="action('confirm', $event)"
            @cancel="action('cancel')"
            @refresh="action('refresh')"
            @restore="restoreQuestion"
            @record-action="recordAction"
            @answer="answerQuestions"
            @saved="adoptRun"
          />
        </div>
        <div class="composer-area">
          <p v-if="recoveryNotice" class="small-label" role="status">
            {{ recoveryNotice }}
          </p>
          <p v-if="error" class="error-banner" role="alert">{{ error }}</p>
          <p v-if="cancelRequested" class="small-label" role="status">
            已请求停止，等待当前模型请求返回后结束。
          </p>
          <div v-if="showUpload || draft.image" class="agent-photo">
            <ImageUpload
              v-if="!draft.image"
              :disabled="working"
              @change="draft.image = $event"
            />
            <div v-else class="attached-photo">
              <img :src="draft.image" alt="待分析的作物照片" /><span
                >照片会与本次问题一起分析</span
              ><button
                class="text-link"
                :disabled="working"
                @click="
                  draft.image = '';
                  showUpload = false;
                "
              >
                移除
              </button>
            </div>
          </div>
          <form class="composer" @submit.prevent="send()">
            <div class="composer-context">
              <Icon name="pin" :size="14" /><span>{{ context }}</span
              ><span v-if="current" class="small-label">继续当前地块对话</span>
            </div>
            <textarea
              v-model="input"
              :disabled="working"
              rows="2"
              maxlength="4000"
              aria-label="向农事助手提问"
              placeholder="描述症状，也可以补充生长阶段、最近浇水和施肥情况…"
              @keydown.enter="enter"
            />
            <div class="composer-actions">
              <button
                type="button"
                class="composer-attach"
                :disabled="working"
                @click="showUpload = !showUpload"
              >
                <Icon name="camera" :size="17" />附上照片</button
              ><span>Shift + Enter 换行</span
              ><button
                class="send-button"
                type="submit"
                :disabled="working || !input.trim()"
                aria-label="发送消息"
              >
                <Icon name="up" :size="20" />
              </button>
            </div>
          </form>
          <p class="composer-hint">
            {{
              user.farmer
                ? "建议给你自己使用，可保存观察清单、记录变化并继续提问。"
                : "登录后开始分析。资料覆盖番茄、小麦与玉米，建议需结合地区与生育期。"
            }}
          </p>
        </div>
      </div>
      <aside class="context-panel">
        <section class="field-shortcuts">
          <h3>田块资料与农事记录</h3>

          <div>
            <button
              class="button secondary"
              :disabled="working"
              @click="openFields('profile')"
            >
              查看资料</button
            ><button
              class="button primary"
              :disabled="working"
              @click="recordToday"
            >
              记农事
            </button>
          </div>
          <router-link
            v-if="user.farmer && !farm.plots.length"
            :to="{ path: '/fields', query: { new: '1', tab: 'profile' } }"
            >添加第一块田 →</router-link
          >
        </section>
        <span class="eyebrow">IN CONTEXT</span>
        <h3>这次关注哪块田</h3>
        <label class="context-selector"
          ><Icon name="leaf" :size="19" /><select
            :value="farm.selectedId"
            :disabled="working"
            aria-label="助手关注的地块"
            @change="
              farm.select(Number(($event.target as HTMLSelectElement).value))
            "
          >
            <option v-if="!farm.plots.length" value="">暂无地块</option>
            <option v-for="p in farm.plots" :key="p.plotId" :value="p.plotId">
              {{ p.plotCode }} · {{ farm.cropName(p.cropId) }}
            </option>
          </select></label
        >
        <p class="small-label">
          环境表包含模拟数据，分析中会标明来源。非番茄地块不会套用番茄知识。
        </p>
        <div class="context-divider"></div>
        <span class="eyebrow">RECENT TASKS</span>
        <h3>最近的任务</h3>
        <p v-if="!history.length" class="small-label">
          {{
            user.farmer
              ? "完成一次分析后，记录会保存在这里。"
              : "登录后查看自己的任务。"
          }}
        </p>
        <div class="run-history">
          <button
            v-for="r in history"
            :key="r.id"
            :class="{ selected: r.id === current?.id }"
            :disabled="working"
            @click="selectRun(r)"
          >
            <b>{{ r.question }}</b
            ><small>{{ r.plotCode }} · {{ statusName(r.status) }}</small>
          </button>
        </div>
        <div class="context-divider"></div>
        <p class="small-label">
          普通诊断照片仅用于本次推理；现场补拍的压缩照片受保护保存，供本账号回看。任务、证据和已确认的工单保存在服务端。
        </p>
      </aside>
    </div>
  </div>
</template>
<style scoped>
.farmer-entry {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
  margin: 0 0 16px;
}
.farmer-entry button {
  text-align: left;
  padding: 14px 16px;
  border: 1px solid #d8e4d1;
  border-radius: 9px;
  background: #f5f9ef;
  color: #355e43;
  font-size: 13px;
}
.farmer-entry button:disabled {
  opacity: 0.5;
}
.field-shortcuts {
  padding: 18px;
  margin: 0 0 20px;
  border-radius: 12px;
  background: #f5efdf;
  border: 1px solid #e2d9bd;
}
.field-shortcuts h3 {
  font-size: 17px;
  margin: 0 0 10px;
}
.field-shortcuts p {
  font-size: 13px;
  line-height: 1.7;
}
.field-shortcuts > div {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}
@media (max-width: 700px) {
  .farmer-entry {
    grid-template-columns: 1fr;
    gap: 6px;
  }
  .farmer-entry button {
    padding: 11px 14px;
  }
}
</style>
