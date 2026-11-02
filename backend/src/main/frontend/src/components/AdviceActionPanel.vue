<script setup lang="ts">
import { computed, ref, watch, onMounted, onBeforeUnmount } from "vue";
import {
  runs,
  type AgentRun,
  type ActionInput,
  type ActionRecord,
  isRunning,
} from "../api/runs";
import { useSaveFeedback } from "../composables/useSaveFeedback";
const feedback = useSaveFeedback(),
  feedbackIndex = ref<number | null>(null);
const props = defineProps<{ run: AgentRun; busy: boolean }>();
const emit = defineEmits<{ saved: [run: AgentRun]; observe: [seed: string] }>();
const actions = computed(() =>
  props.run.plan?.actions.length
    ? props.run.plan.actions
    : props.run.review?.actionReviews?.length
      ? props.run.review.actionReviews.map((a) => a.nextAction)
      : props.run.review?.nextActions || [],
);
const eligible = computed(
  () =>
    props.run.mode !== "planting" &&
    props.run.plotId != null &&
    [
      "needs_input",
      "awaiting_confirmation",
      "care_saved",
      "completed",
      "review_ready",
    ].includes(props.run.status) &&
    !isRunning(props.run),
);
const latest = computed(() => {
  const rows = new Map<number, ActionRecord>();
  for (const r of props.run.actionRecords || []) {
    const previous = rows.get(r.actionIndex);
    if (
      !previous ||
      r.observedAt > previous.observedAt ||
      (r.observedAt === previous.observedAt &&
        r.submittedAt >= previous.submittedAt)
    )
      rows.set(r.actionIndex, r);
  }
  return rows;
});
const labels = {
  done: "自报已完成",
  partial: "自报部分完成",
  not_done: "自报尚未执行",
};
const editing = ref<number | null>(null),
  note = ref(""),
  result = ref<ActionInput["result"]>("done"),
  saving = ref(false),
  error = ref(""),
  message = ref(""),
  scheduleOpen = ref(false),
  due = ref(""),
  clock = ref(Date.now());
function localTime(value = Date.now()) {
  const date = new Date(value);
  return new Date(value - date.getTimezoneOffset() * 60000)
    .toISOString()
    .slice(0, 16);
}
const observed = ref(localTime());
const date = (value: number) =>
  new Date(value).toLocaleString("zh-CN", {
    timeZone: "Asia/Shanghai",
    month: "2-digit",
    day: "2-digit",
    hour: "2-digit",
    minute: "2-digit",
    hour12: false,
  });
let generation = 0,
  submissionId = crypto.randomUUID(),
  fingerprint = "",
  ticker: ReturnType<typeof setInterval> | undefined;
watch(
  () => props.run.id,
  () => {
    generation++;
    feedback.reset();
    feedbackIndex.value = null;
    editing.value = null;
    note.value = "";
    error.value = "";
    message.value = "";
    saving.value = false;
    scheduleOpen.value = false;
    due.value = "";
    fingerprint = "";
    submissionId = crypto.randomUUID();
  },
  { immediate: true },
);
onMounted(
  () => (ticker = setInterval(() => (clock.value = Date.now()), 30000)),
);
onBeforeUnmount(() => {
  generation++;
  clearInterval(ticker);
});
function edit(index: number) {
  if (saving.value || props.busy) return;
  if (editing.value === index) return;
  if (editing.value !== null && editing.value !== index && note.value.trim()) {
    error.value = "请先保存或取消当前记录";
    return;
  }
  editing.value = index;
  observed.value = localTime();
  result.value = "done";
  error.value = "";
  message.value = "";
}
async function save() {
  if (editing.value == null || saving.value || props.busy) return;
  const observedAt = new Date(observed.value).getTime();
  if (
    !Number.isFinite(observedAt) ||
    observedAt > Date.now() + 300000 ||
    observedAt < Date.now() - 30 * 86400000
  ) {
    error.value = "请选择最近30天内的实际发生时间";
    return;
  }
  if (!note.value.trim()) {
    error.value = "请填写实际做了什么或未执行原因";
    return;
  }
  const body = {
    actionIndex: editing.value,
    result: result.value,
    note: note.value.trim(),
    observedAt,
  };
  const encoded = JSON.stringify(body);
  if (fingerprint && fingerprint !== encoded)
    submissionId = crypto.randomUUID();
  fingerprint = encoded;
  const v = generation;
  saving.value = true;
  error.value = "";
  try {
    const saved = await runs.recordAction(props.run.id, {
      ...body,
      submissionId,
    });
    if (v !== generation) return;
    note.value = "";
    editing.value = null;
    fingerprint = "";
    submissionId = crypto.randomUUID();
    message.value = "已记入这块田的农事记录";
    feedbackIndex.value = body.actionIndex;
    feedback.success();
    emit("saved", saved);
  } catch (e) {
    if (v === generation)
      error.value = (e as Error).message + "；内容已保留，可用原提交重试";
  } finally {
    if (v === generation) saving.value = false;
  }
}
async function setReminder(value?: number) {
  if (saving.value || props.busy) return;
  const at = value ?? new Date(due.value).getTime();
  if (
    !Number.isFinite(at) ||
    (at !== 0 && (at <= Date.now() || at > Date.now() + 90 * 86400000))
  ) {
    error.value = "请选择未来90天内的复查时间";
    return;
  }
  const v = generation;
  saving.value = true;
  error.value = "";
  try {
    const saved = await runs.remind(props.run.id, at);
    if (v !== generation) return;
    scheduleOpen.value = false;
    message.value = at ? "已设置站内提醒" : "已取消复查提醒";
    emit("saved", saved);
  } catch (e) {
    if (v === generation) error.value = (e as Error).message;
  } finally {
    if (v === generation) saving.value = false;
  }
}
function observe() {
  const seed = [...(props.run.actionRecords || [])]
    .sort(
      (a, b) => a.observedAt - b.observedAt || a.submittedAt - b.submittedAt,
    )
    .slice(-3)
    .map(
      (r) =>
        `${r.action.slice(0, 60)}：${labels[r.result]}，${date(r.observedAt)}；${r.note.slice(0, 140)}`,
    )
    .join("\n");
  emit("observe", seed ? "已保存农事记录摘要（用户自报）：\n" + seed : "");
}
</script>
<template>
  <section v-if="eligible" class="advice-actions" aria-label="建议后续行动">
    <header>
      <div>
        <span class="small-label">{{ run.plotCode }}</span>
        <h3>{{ actions.length ? "今天先做什么" : "继续观察与复查" }}</h3>
      </div>
      <button class="text-link" :disabled="busy || saving" @click="observe">
        补充观察
      </button>
    </header>
    <p v-if="run.plan?.prerequisites?.length" class="action-prerequisite">
      适用前提：{{ run.plan.prerequisites.join("；") }}
    </p>
    <ol>
      <li v-for="(action, index) in actions" :key="index">
        <div class="action-step">
          <span>{{ index + 1 }}</span>
          <p>{{ action }}</p>
          <button
            :disabled="
              busy ||
              saving ||
              (feedback.succeeded.value && feedbackIndex === index)
            "
            :class="{
              'save-success':
                feedback.succeeded.value && feedbackIndex === index,
            }"
            @click="edit(index)"
          >
            {{
              feedback.succeeded.value && feedbackIndex === index
                ? "✓ 已记录"
                : latest.has(index)
                  ? "补充记录"
                  : "记录已完成"
            }}
          </button>
        </div>
        <small v-if="latest.get(index)" class="action-receipt"
          >{{ labels[latest.get(index)!.result] }} ·
          {{ date(latest.get(index)!.observedAt)
          }}<span>{{ latest.get(index)!.note }}</span></small
        >
        <form
          v-if="editing === index"
          class="action-record-form"
          @submit.prevent="save"
        >
          <label
            >实际执行情况<select
              v-model="result"
              aria-label="实际执行情况"
              :disabled="saving"
            >
              <option value="done">已完成</option>
              <option value="partial">部分完成</option>
              <option value="not_done">尚未执行</option>
            </select></label
          ><label
            >实际发生时间<input
              v-model="observed"
              type="datetime-local"
              required
              :max="localTime()"
              aria-label="实际发生时间"
              :disabled="saving" /></label
          ><label class="action-note"
            >实际记录<textarea
              v-model="note"
              maxlength="400"
              required
              rows="2"
              :disabled="saving"
              aria-label="实际记录"
              placeholder="写下实际操作、观察到的变化，或未执行的原因"
            ></textarea>
          </label>
          <footer>
            <small>农户自报，不等于已验证效果</small
            ><button
              type="button"
              :disabled="saving"
              @click="
                editing = null;
                note = '';
              "
            >
              取消</button
            ><button
              type="submit"
              class="button primary"
              :disabled="saving || busy"
            >
              {{ saving ? "保存中…" : "保存实际记录" }}
            </button>
          </footer>
        </form>
      </li>
    </ol>
    <section class="action-review">
      <p v-if="run.plan?.whenToReview || run.review?.whenToReview">
        <b>何时复查</b>{{ run.plan?.whenToReview || run.review?.whenToReview }}
      </p>
      <div
        v-if="run.reviewReminderAt"
        class="action-reminder"
        :class="{ due: run.reviewReminderAt <= clock }"
      >
        <span
          >{{ run.reviewReminderAt <= clock ? "到了复查时间" : "已设复查" }} ·
          {{ date(run.reviewReminderAt) }}</span
        ><button :disabled="saving || busy" @click="observe">开始复查</button
        ><button
          class="text-link"
          :disabled="saving || busy"
          @click="setReminder(0)"
        >
          取消提醒
        </button>
      </div>
      <button
        v-else
        class="text-link"
        :disabled="saving || busy"
        @click="scheduleOpen = !scheduleOpen"
      >
        设置复查时间
      </button>
      <form
        v-if="scheduleOpen"
        class="action-reminder-form"
        @submit.prevent="setReminder()"
      >
        <label
          >复查时间<input
            v-model="due"
            required
            type="datetime-local"
            :min="localTime()"
            aria-label="复查时间"
            :disabled="saving" /></label
        ><button class="button secondary" :disabled="saving || busy">
          保存提醒</button
        ><small>仅在站内显示，实际观察后再提交复查。</small>
      </form>
    </section>
    <p v-if="message" class="action-success" role="status">{{ message }}</p>
    <p v-if="error" class="error-banner" role="alert">{{ error }}</p>
  </section>
</template>
