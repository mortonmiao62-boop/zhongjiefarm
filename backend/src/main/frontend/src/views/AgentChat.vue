<script setup lang="ts">
import {
  computed,
  nextTick,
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
import PhotoQuestionGuide from "../components/PhotoQuestionGuide.vue";
import { formatDate } from "../utils/date";
import {
  canRecognizeSpeech,
  canSpeak,
  createVoiceInput,
  speak,
  cancelSpeak,
} from "../composables/useSpeech";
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
const contextOpen = ref(false);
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
const deleteDialog = ref<HTMLDialogElement>();
const deletingRun = ref<AgentRun | null>(null);
const deleting = ref(false);
const deleteError = ref("");
function askDelete(run: AgentRun) {
  deletingRun.value = run;
  deleteError.value = "";
  deleteDialog.value?.showModal();
}
async function deleteHistory() {
  if (!deletingRun.value || deleting.value) return;
  const owner = user.farmer?.farmerId;
  deleting.value = true;
  deleteError.value = "";
  try {
    const removed = await runs.remove(deletingRun.value.id);
    if (owner !== user.farmer?.farmerId) return;
    history.value = history.value.filter((r) => !removed.includes(r.id));
    if (current.value && removed.includes(current.value.id)) reset();
    deleteDialog.value?.close();
    await loadHistory();
  } catch (e) {
    deleteError.value = (e as Error).message;
  } finally {
    deleting.value = false;
  }
}
function openPhoto() {
  showUpload.value = true;
}
function usePhotoExample() {
  const crop =
    farm.selected?.plotStatus === 1
      ? farm.cropName(farm.selected.cropId)
      : "小麦";
  input.value = `${crop}下部叶片发黄，持续3天，前天浇过水。请结合照片告诉我先检查什么，还需要补拍哪里？`;
  openPhoto();
}
const reminderNow = ref(Date.now());
let reminderTicker: ReturnType<typeof setInterval> | undefined;
onActivated(() => {
  reminderNow.value = Date.now();
  clearInterval(reminderTicker);
  reminderTicker = setInterval(() => (reminderNow.value = Date.now()), 30000);
});
onDeactivated(() => clearInterval(reminderTicker));
onBeforeUnmount(() => clearInterval(reminderTicker));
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
  if (!current.value || working.value) return;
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
    if (v === version) {
      history.value = list;
      const refreshed = list.find((r) => r.id === current.value?.id);
      if (refreshed && !isRunning(current.value)) current.value = refreshed;
    }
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
    deleteDialog.value?.close();
    deletingRun.value = null;
    deleteError.value = "";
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
  deleteDialog.value?.close();
  visible = false;
  stopPolling();
});
onBeforeUnmount(() => {
  disconnectStream();
  visible = false;
  version++;
  stopPolling();
});
const questionInput = ref<HTMLTextAreaElement | null>(null);

// —— 语音能力（浏览器原生，不支持时按钮自动隐藏）——
const voiceSupported = canRecognizeSpeech();
const speakSupported = canSpeak();
const listening = ref(false);
const voiceInterim = ref("");
const speaking = ref(false);
let voiceSession: { stop: () => void } | null = null;
function stopListening() {
  voiceSession?.stop();
  voiceSession = null;
  listening.value = false;
  voiceInterim.value = "";
}
function toggleListening() {
  if (working.value) return;
  if (listening.value) {
    stopListening();
    return;
  }
  error.value = "";
  const prefix = input.value.trim();
  voiceSession = createVoiceInput(
    (text, isFinal) => {
      if (isFinal) {
        input.value = prefix ? `${prefix}${text}` : text;
        stopListening();
        nextTick(() => questionInput.value?.focus());
      } else {
        voiceInterim.value = text;
      }
    },
    (message) => {
      stopListening();
      if (message) error.value = message;
    },
  );
  if (voiceSession) listening.value = true;
  else error.value = "当前浏览器不支持语音输入，请使用键盘输入。";
}
function toggleSpeak() {
  if (!current.value?.answer) return;
  if (speaking.value) {
    cancelSpeak();
    speaking.value = false;
    return;
  }
  speaking.value = speak(current.value.answer, () => (speaking.value = false));
}
onBeforeUnmount(() => {
  stopListening();
  cancelSpeak();
});

function reset() {
  if (working.value) return;
  version++;
  disconnectStream();
  stopPolling();
  current.value = null;
  input.value = "";
  draft.image = "";
  showUpload.value = false;
  error.value = "";
  lastPhoto.value = null;
  recoveryNotice.value = "";
}
async function startNewConversation() {
  if (working.value) return;
  reset();
  if (route.query.run || route.query.q || route.query.photo || route.query.fromRecord) {
    await router.replace({
      path: "/assistant",
      query: farm.selectedId == null ? {} : { plot: String(farm.selectedId) },
    });
  }
  await nextTick();
  questionInput.value?.focus();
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
  [() => route.query.run, () => user.farmer?.farmerId, () => route.path],
  async ([id, fid]) => {
    if (
      route.path !== "/assistant" ||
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
      if (
        v === version &&
        route.path === "/assistant" &&
        route.query.run === id
      )
        await selectRun(r);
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
function sendOnEnter(event: KeyboardEvent) {
  if (event.shiftKey || event.isComposing || event.keyCode === 229) return;
  event.preventDefault();
  if (!event.repeat && !working.value && (input.value.trim() || draft.image))
    void send();
}
async function send(answers?: Record<string, string>) {
  if ((!input.value.trim() && !draft.image) || working.value) return;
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
      question: input.value.trim() || "请观察这张作物照片，并说明先检查什么。",
      plotId: farm.selected.plotId,
      imageBase64: draft.image || undefined,
      previousRunId: current.value?.contextChanged
        ? undefined
        : current.value?.id,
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
watch(
  () => route.query.photo,
  (photo) => {
    if (photo === "1") showUpload.value = true;
  },
  { immediate: true },
);
</script>
<template>
  <PlantingWorkspace
    v-if="route.query.mode === 'planting'"
    @login="emit('login')"
  />
  <div
    v-else
    class="agent-page studio-agent page-enter"
    :class="{ 'context-open': contextOpen }"
  >
    <section class="agent-toolbar">
      <div>
        <h1>
          <Icon name="leaf" :size="23" />农事助手<span class="small-ai-badge"
            >AI</span
          >
        </h1>
        <router-link v-if="farm.selected" to="/" class="text-link"
          >返回农田 · {{ farm.selected.plotCode }}</router-link
        >
      </div>
      <button
        type="button"
        class="button secondary context-toggle"
        :aria-expanded="contextOpen"
        aria-controls="agent-context-panel"
        @click="contextOpen = !contextOpen"
      >
        田块与历史
      </button>
      <button
        v-if="speakSupported && current?.answer"
        type="button"
        class="button secondary"
        :aria-pressed="speaking"
        @click="toggleSpeak"
      >
        <Icon :name="speaking ? 'volumeOff' : 'volume'" :size="16" />{{
          speaking ? "停止朗读" : "朗读"
        }}
      </button>
      <button type="button" class="button secondary" :disabled="working" @click="startNewConversation">
        <Icon name="plus" :size="16" />{{ current ? "返回助手首页" : "新对话" }}
      </button>
    </section>
    <nav class="farmer-entry" aria-label="种植助手快捷入口">
      <button
        :disabled="working"
        @click="
          router.push({ path: '/assistant', query: { mode: 'planting' } })
        "
      >
        种植规划 →
      </button>
      <button :disabled="working" :aria-pressed="showUpload" @click="openPhoto">
        <Icon name="camera" :size="18" />拍照问作物
      </button>
      <button :disabled="working" @click="recordToday">记农事 →</button>
    </nav>
    <div class="agent-layout agent-v1">
      <div class="conversation">
        <div class="conversation-scroll">
          <div v-if="!current && !showUpload" class="chat-welcome">
            <span class="assistant-emblem"
              ><Icon name="leaf" :size="37"
            /></span>
            <h2>今天想解决什么？</h2>
            <div class="diff-card" aria-label="种界与普通 AI 助手的区别">
              <div class="diff-col diff-other">
                <span class="diff-tag">一般 AI 助手</span>
                <p class="diff-line">“这是晚疫病，直接用甲霜灵。”</p>
                <small>给一个看似确定的答案</small>
              </div>
              <div class="diff-col diff-self">
                <span class="diff-tag"
                  ><Icon name="leaf" :size="12" />种界 · 农事助手</span
                >
                <p class="diff-line">“我看到叶片发黄，但无法确定原因。先看这 3 处，再判断。”</p>
                <small>先说不确定，靠现场复查收敛</small>
              </div>
            </div>
            <div class="question-list">
              <button
                @click="
                  input =
                    '番茄下部叶片发黄，请告诉我自己先检查哪里、怎么观察，还需要补充什么信息，并整理为我的观察清单。';
                  openPhoto();
                "
              >
                <Icon name="camera" :size="20" /><span
                  ><b>叶片发黄，该先检查什么？</b><small>叶片观察</small></span
                ><Icon name="arrow" :size="17" /></button
              ><button
                @click="
                  input =
                    '分析当前地块近24小时环境，说明数据来源和局限，是否还需要测量土壤水分？'
                "
              >
                <Icon name="drop" :size="20" /><span
                  ><b>这块田需要浇水吗？</b><small>水分管理</small></span
                ><Icon name="arrow" :size="17" />
              </button>
            </div>
            <p v-if="farm.demo" class="sample-notice">
              当前为示例地块。登录后使用真实账号数据；未登录不会调用模型或创建工单。
            </p>
          </div>
          <PhotoQuestionGuide
            v-else-if="!current"
            :attached="!!draft.image"
            @example="usePhotoExample"
            @back="showUpload = false"
          />
          <AgentRunCard
            v-else
            :run="current"
            :busy="busy || cancelRequested"
            @confirm="action('confirm', $event)"
            @cancel="action('cancel')"
            @refresh="action('refresh')"
            @restore="restoreQuestion"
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
                >本次提问的照片</span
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
              <Icon name="pin" :size="14" /><span>{{ context }}</span>
            </div>
            <textarea
              ref="questionInput"
              v-model="input"
              @keydown.enter="sendOnEnter"
              :disabled="working"
              rows="2"
              maxlength="4000"
              aria-label="向农事助手提问"
              placeholder="描述田里情况，补充最近的浇水、施肥等操作…"
            />
            <p v-if="voiceInterim" class="voice-interim" role="status">
              <Icon name="mic" :size="13" />正在听：{{ voiceInterim }}
            </p>
            <div class="composer-actions">
              <button
                v-if="voiceSupported"
                type="button"
                class="composer-attach voice-button"
                :class="{ listening }"
                :disabled="working"
                :aria-pressed="listening"
                :aria-label="listening ? '停止语音输入' : '语音输入'"
                @click="toggleListening"
              >
                <Icon :name="listening ? 'close' : 'mic'" :size="17" />{{
                  listening ? "停止" : "语音输入"
                }}</button
              ><button
                type="button"
                class="composer-attach"
                :disabled="working"
                @click="showUpload = !showUpload"
              >
                <Icon name="camera" :size="17" />附上照片</button
              ><span>Enter 发送 · Shift+Enter 换行</span
              ><button
                class="send-button"
                type="submit"
                :disabled="working || (!input.trim() && !draft.image)"
                aria-label="发送消息"
              >
                <Icon name="up" :size="20" />
              </button>
            </div>
          </form>
        </div>
      </div>
      <aside id="agent-context-panel" class="context-panel">
        <h3>当前田块</h3>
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
        <div class="field-links">
          <button :disabled="working" @click="openFields('profile')">
            田块资料 ↗
          </button>
          <button :disabled="working" @click="recordToday">记农事 ↗</button>
        </div>
        <div class="context-divider"></div>
        <h3>
          历史对话 <span>{{ history.length }}</span>
        </h3>
        <p v-if="!history.length" class="small-label">
          {{ user.farmer ? "暂无任务" : "登录后查看自己的任务。" }}
        </p>
        <div class="run-history">
          <div
            class="history-item"
            v-for="r in history"
            :key="r.id"
            :class="{ selected: r.id === current?.id }"
          >
            <button
              class="history-open"
              :disabled="working"
              @click="selectRun(r)"
            >
              <b>{{ r.question }}</b
              ><small>{{ r.plotCode }} · {{ statusName(r.status) }}</small>
              <small v-if="r.reviewReminderAt" class="history-reminder"
                >{{
                  r.reviewReminderAt <= reminderNow ? "已到复查时间" : "待复查"
                }}
                ·
                {{ formatDate(r.reviewReminderAt) }}</small
              >
            </button>
            <button
              class="history-delete"
              :aria-label="'删除对话：' + r.question"
              :disabled="working || isRunning(r) || deleting"
              @click="askDelete(r)"
            >
              <Icon name="trash" :size="16" />
            </button>
          </div>
        </div>
        <div class="context-divider"></div>
        <details class="small-label">
          <summary>照片与记录说明</summary>
          <p>
            普通诊断照片仅用于本次推理；现场补拍照片受保护保存，供本人回看。任务与证据保存在服务端。
          </p>
        </details>
      </aside>
    </div>
    <dialog
      ref="deleteDialog"
      class="history-delete-dialog"
      aria-labelledby="delete-history-title"
      @cancel="deleting && $event.preventDefault()"
    >
      <h2 id="delete-history-title">删除这条对话？</h2>
      <p>后续追问也会删除，已保存的农事记录不受影响。</p>
      <p v-if="deleteError" class="error-banner" role="alert">
        {{ deleteError }}
      </p>
      <div>
        <button :disabled="deleting" @click="deleteDialog?.close()">保留</button
        ><button
          class="delete-confirm"
          :disabled="deleting"
          @click="deleteHistory"
        >
          {{ deleting ? "删除中…" : "确认删除" }}
        </button>
      </div>
    </dialog>
  </div>
</template>
<style scoped>
.agent-page.studio-agent .conversation-scroll:has(.photo-guide) {
  height: auto;
  min-height: 0;
  max-height: 560px;
}
.agent-page.studio-agent .agent-photo :deep(.upload) {
  display: flex;
  flex-direction: row;
  align-items: center;
  justify-content: flex-start;
  flex-wrap: wrap;
  gap: 10px;
  text-align: left;
}
.agent-page.studio-agent .agent-photo :deep(.hint) {
  display: flex;
  align-items: center;
  flex-basis: 100%;
  gap: 10px;
}
.agent-page.studio-agent .agent-photo :deep(.hint p) {
  margin: 0;
  font-size: 12px;
}
.agent-page.studio-agent .agent-photo :deep(.ico) {
  margin: 0;
  width: auto;
  height: auto;
  background: none;
  box-shadow: none;
}
.agent-page.studio-agent .agent-photo :deep(.ico svg) {
  width: 22px;
  height: 22px;
}
.agent-page.studio-agent .agent-photo :deep(.small-label) {
  display: none;
}
.agent-page.studio-agent .agent-photo :deep(button) {
  margin: 0;
  padding: 8px 10px;
  font-size: 12px;
}
.agent-page.studio-agent .agent-photo :deep(.pick) {
  min-height: 48px;
  padding: 10px 18px;
  border-radius: 10px;
  font-size: 14px;
}
.agent-page.studio-agent .agent-photo :deep(.pick) {
  flex: 1 1 120px;
  background: #285b45;
  border: 1px solid #285b45;
  color: #fff;
  font-weight: 600;
}
.agent-page.studio-agent .run-history .history-delete {
  background: transparent;
  box-shadow: none;
  border: 0;
}
.agent-page.studio-agent .run-history .history-open {
  background: transparent;
}
.agent-page.studio-agent .agent-layout {
  grid-template-columns: minmax(0, 1fr) 244px;
  gap: 20px;
  align-items: start;
}
.agent-page.studio-agent .context-panel {
  order: 0;
  position: static;
  padding: 20px 16px;
  max-height: 760px;
  border: 1px solid #e8e9e0;
  border-radius: 16px;
  background: #f4f4ee;
}
.agent-page.studio-agent .context-panel h3 {
  display: flex;
  justify-content: space-between;
  color: #5d7168;
  font-size: 12px;
}
.agent-page.studio-agent .context-panel h3 span {
  color: #87958d;
}
.agent-page.studio-agent .context-selector {
  border: 1px solid #dbe3dc;
  background: #fff;
  border-radius: 9px;
}
.agent-page.studio-agent .context-selector select {
  min-width: 0;
  width: 100%;
  color: #344f43;
  background: transparent;
}
.agent-page.studio-agent .field-links {
  display: flex;
  justify-content: space-between;
  gap: 8px;
  margin-top: 12px;
}
.field-links button {
  border: 0;
  background: none;
  padding: 4px 0;
  color: #6c8076;
  font-size: 11px;
  cursor: pointer;
}
.agent-page.studio-agent .context-divider {
  margin: 22px 0;
  background: #dce3dc;
}
.agent-page.studio-agent .conversation {
  border: 1px solid #e0e4df;
  border-radius: 18px;
  background: #fffefa;
  box-shadow: 0 12px 36px #23443808;
}
.agent-page.studio-agent .conversation-scroll {
  height: clamp(340px, 48vh, 540px);
  padding: 28px;
  overflow: auto;
}
.agent-page.studio-agent .chat-welcome {
  margin: 20px auto 28px;
}
.agent-page.studio-agent .assistant-emblem {
  margin: 0 auto 20px;
  background: #e5eee7;
  color: #386b54;
  border-radius: 20px;
}
.agent-page.studio-agent .chat-welcome h2 {
  color: #294b3e;
  font-size: 28px;
  letter-spacing: -0.03em;
}
.agent-page.studio-agent .question-list {
  margin-top: 24px;
  gap: 12px;
}
.agent-page.studio-agent .question-list button {
  background: #faf9f4;
  border: 1px solid #e5e6dd;
  border-radius: 12px;
  color: #3e6352;
}
.agent-page.studio-agent .question-list b {
  color: #365346;
  font-size: 13px;
}
.agent-page.studio-agent .question-list small {
  color: #879186;
}
.agent-page.studio-agent .composer-area {
  padding: 16px 22px 22px;
  background: #fffefa;
  border-top: 1px solid #edf0e9;
}
.agent-page.studio-agent .composer {
  background: #f7f8f4;
  border: 1px solid #d9e2d9;
  border-radius: 14px;
  box-shadow: none;
}
.agent-page.studio-agent .composer:focus-within {
  border-color: #82a993;
  box-shadow: 0 0 0 3px #43815c0c;
}
.agent-page.studio-agent .composer textarea {
  background: transparent;
  color: #2d483d;
  font-size: 14px;
  line-height: 1.75;
}
.agent-page.studio-agent .composer-context {
  color: #7a8b7f;
}
.agent-page.studio-agent .send-button {
  background: #285b45;
  color: #fff;
  border-radius: 10px;
}
.agent-page.studio-agent .composer-attach {
  color: #4e7c8c;
}
.agent-page.studio-agent .farmer-entry {
  display: flex;
  gap: 8px;
  margin-bottom: 18px;
}
.agent-page.studio-agent .farmer-entry button {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  background: #fffefa;
  border: 1px solid #dde4dc;
  color: #526e5e;
  border-radius: 10px;
  padding: 11px 16px;
}
.agent-page.studio-agent .farmer-entry button[aria-pressed="true"] {
  color: #366c80;
  background: #eaf3f6;
  border-color: #b7d2dd;
}
.agent-page.studio-agent .agent-photo {
  margin-bottom: 12px;
}
.agent-page.studio-agent .agent-photo :deep(.upload) {
  padding: 14px;
  min-height: 0;
  background: #f1f6f7;
  border-color: #c6dbe2;
}
.agent-page.studio-agent .run-history {
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.agent-page.studio-agent .history-item {
  display: flex;
  align-items: start;
  gap: 2px;
  border: 1px solid transparent;
  border-radius: 10px;
  min-width: 0;
}
.agent-page.studio-agent .history-item:hover {
  background: #e6ece6;
}
.agent-page.studio-agent .history-item.selected {
  background: #fffefa;
  border-color: #d2ded2;
}
.agent-page.studio-agent .history-open {
  display: block;
  text-align: left;
  flex: 1;
  width: 0;
  min-width: 0;
  margin: 0;
  padding: 12px 8px;
  background: transparent;
  border: 0;
  border-radius: 9px;
  box-shadow: none;
}
.agent-page.studio-agent .history-open b {
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  white-space: normal;
  overflow: hidden;
  color: #385247;
  font-size: 12px;
  line-height: 1.65;
  font-weight: 500;
}
.agent-page.studio-agent .history-open small {
  display: block;
  margin-top: 5px;
  color: #8b978d;
  font-size: 10px;
  line-height: 1.5;
}
.agent-page.studio-agent .history-delete {
  display: grid;
  place-items: center;
  flex: 0 0 30px;
  width: 30px;
  min-height: 32px;
  padding: 6px;
  margin: 7px 3px 0 0;
  background: transparent;
  border: 0;
  border-radius: 7px;
  color: #8d9b91;
  cursor: pointer;
}
.agent-page.studio-agent .history-delete:hover:not(:disabled) {
  color: #ad5d4b;
  background: #f5e8e2;
}
.agent-page.studio-agent .history-delete:disabled {
  opacity: 0.35;
  cursor: default;
}
.history-delete-dialog {
  width: min(380px, calc(100vw - 48px));
  box-sizing: border-box;
  border: 1px solid #e0e4dc;
  border-radius: 18px;
  padding: 26px;
  background: #fffefa;
  box-shadow: 0 24px 80px #173a352b;
}
.history-delete-dialog::backdrop {
  background: #162e2a60;
  backdrop-filter: blur(4px);
}
.history-delete-dialog h2 {
  margin: 0 0 12px;
  color: #294a3b;
  font-size: 20px;
}
.history-delete-dialog p {
  color: #7b867d;
  font-size: 13px;
  line-height: 1.8;
}
.history-delete-dialog > div {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  margin-top: 24px;
}
.history-delete-dialog button {
  padding: 10px 16px;
  border: 1px solid #dce2d8;
  border-radius: 8px;
  background: #f5f6f1;
  color: #546b5b;
  cursor: pointer;
}
.history-delete-dialog .delete-confirm {
  border-color: #a75b49;
  background: #a75b49;
  color: #fff;
}
@media (max-width: 1000px) {
  .agent-page.studio-agent .agent-layout {
    grid-template-columns: minmax(0, 1fr);
  }
  .agent-page.studio-agent .context-panel {
    display: none;
    max-height: 420px;
  }
  .agent-page.studio-agent.context-open .context-panel {
    display: block;
    order: -1;
  }
  .agent-page.studio-agent .context-toggle {
    display: inline-flex;
  }
}
@media (max-width: 600px) {
  .agent-page.studio-agent .conversation-scroll {
    padding: 20px 16px;
    height: 390px;
  }
  .agent-page.studio-agent .composer-area {
    padding: 12px;
  }
  .agent-page.studio-agent .chat-welcome h2 {
    font-size: 24px;
  }
  .agent-page.studio-agent .question-list {
    grid-template-columns: 1fr;
  }
  .agent-page.studio-agent .farmer-entry {
    flex-wrap: wrap;
    gap: 6px;
  }
  .agent-page.studio-agent .farmer-entry button {
    padding: 10px 12px;
    font-size: 12px;
  }
}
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
/* 差异化对比卡：沿用 question-list 的纸白/深绿配色与圆角体系 */
.agent-page.studio-agent .diff-card {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
  margin: 18px 0 2px;
}
.agent-page.studio-agent .diff-col {
  border: 1px solid #e5e6dd;
  border-radius: 12px;
  background: #faf9f4;
  padding: 13px 14px;
  min-width: 0;
}
.agent-page.studio-agent .diff-col.diff-self {
  background: #eef4ec;
  border-color: #cddfc9;
}
.agent-page.studio-agent .diff-tag {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 11px;
  letter-spacing: 0.3px;
  color: #8b9587;
}
.agent-page.studio-agent .diff-self .diff-tag {
  color: #386b54;
  font-weight: 600;
}
.agent-page.studio-agent .diff-line {
  margin: 8px 0 7px;
  font-size: 12px;
  line-height: 1.65;
  color: #6b7368;
}
.agent-page.studio-agent .diff-self .diff-line {
  color: #2c4a3b;
  font-weight: 500;
}
.agent-page.studio-agent .diff-col small {
  font-size: 10px;
  color: #98a092;
}
.agent-page.studio-agent .diff-self small {
  color: #5c8067;
}
@media (max-width: 600px) {
  .agent-page.studio-agent .diff-card {
    grid-template-columns: 1fr;
  }
}
/* 语音交互：沿用 composer-attach 蓝色系，不引入新色板 */
.agent-page.studio-agent .composer-attach.voice-button {
  color: #4e7c8c;
}
.agent-page.studio-agent .composer-attach.voice-button.listening {
  color: #ad5d4b;
  background: #f5e8e2;
  border-radius: 6px;
  padding: 2px 6px;
}
.agent-page.studio-agent .voice-interim {
  display: flex;
  align-items: center;
  gap: 6px;
  margin: 0 0 8px;
  font-size: 12px;
  color: #5a7c88;
}
</style>
