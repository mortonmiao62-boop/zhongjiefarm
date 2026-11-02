<script setup lang="ts">
import { ref, onMounted, onBeforeUnmount } from "vue";
import { adminRequest } from "../api/admin";
const props = defineProps<{
  alert: { id: number; plotName: string; kind: string; time: string };
}>();
const emit = defineEmits<{ close: []; saved: [] }>();
interface History {
  state: string;
  version: number;
  entries: {
    id: number;
    state: string;
    note: string;
    operator: string;
    time: number;
  }[];
  limited: boolean;
  legacyNote: string | null;
  legacyTime: string | null;
}
const dialog = ref<HTMLDialogElement>(),
  history = ref<History>(),
  state = ref("contacted"),
  note = ref(""),
  loading = ref(false),
  saving = ref(false),
  error = ref("");
const labels: Record<string, string> = {
  waiting: "待核实",
  contacted: "已联系",
  processed: "已处理",
};
let disposed = false,
  controller: AbortController | undefined;
const date = (value: number | string) =>
  new Date(value).toLocaleString("zh-CN", {
    timeZone: "Asia/Shanghai",
    hour12: false,
  });
async function load() {
  controller?.abort();
  controller = new AbortController();
  loading.value = true;
  error.value = "";
  try {
    const result = await adminRequest<History>(
      `/alerts/${props.alert.id}/followups`,
      { signal: controller.signal },
    );
    if (disposed) return;
    history.value = result;
    if (result.state === "processed") state.value = "processed";
  } catch (e) {
    if (!disposed)
      error.value = e instanceof Error ? e.message : "跟进记录读取失败";
  } finally {
    if (!disposed) loading.value = false;
  }
}
async function save() {
  if (!history.value || saving.value || !note.value.trim()) return;
  saving.value = true;
  error.value = "";
  try {
    const result = await adminRequest<History>(
      `/alerts/${props.alert.id}/followups`,
      {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          state: state.value,
          note: note.value.trim(),
          expectedVersion: history.value.version,
        }),
      },
    );
    if (disposed) return;
    history.value = result;
    note.value = "";
    emit("saved");
  } catch (e) {
    if (!disposed)
      error.value =
        e instanceof Error &&
        !["AbortError", "TypeError", "SyntaxError"].includes(e.name)
          ? e.message
          : "提交结果未确认，请先刷新跟进记录后核对，备注已保留";
  } finally {
    if (!disposed) saving.value = false;
  }
}
function close() {
  if (!saving.value) emit("close");
}
onMounted(() => {
  dialog.value?.showModal();
  void load();
});
onBeforeUnmount(() => {
  disposed = true;
  controller?.abort();
});
</script>
<template>
  <dialog
    ref="dialog"
    class="screen-menu admin-followup-dialog"
    aria-labelledby="followup-title"
    @cancel.prevent="close"
    @click="$event.target === dialog && close()"
  >
    <header>
      <div>
        <span>{{ alert.plotName }}</span>
        <h2 id="followup-title">提醒跟进</h2>
      </div>
      <button aria-label="关闭跟进" :disabled="saving" @click="close">✕</button>
    </header>
    <div class="followup-warning">
      <strong>{{ alert.kind }}</strong
      ><small>{{ date(alert.time) }} · 天气参考，需现场核实</small>
    </div>
    <p v-if="error" class="followup-error" role="alert">{{ error }}</p>
    <form @submit.prevent="save">
      <div class="followup-state">
        <span>当前：{{ history ? labels[history.state] : "读取中" }}</span
        ><button type="button" :disabled="loading || saving" @click="load">
          刷新跟进记录
        </button>
      </div>
      <label
        >跟进状态<select
          v-model="state"
          :disabled="!history || loading || saving"
          aria-label="跟进状态"
        >
          <option value="contacted" :disabled="history?.state === 'processed'">
            已联系
          </option>
          <option value="processed">已处理</option>
        </select></label
      >
      <label
        >实际跟进备注<textarea
          v-model="note"
          required
          maxlength="500"
          rows="3"
          :disabled="saving"
          placeholder="填写实际联系、核实或处理情况"
          aria-label="实际跟进备注"
        ></textarea>
      </label>
      <div class="followup-submit">
        <small>已处理仅表示跟进完成，不代表田间风险解除。</small
        ><button
          type="submit"
          :disabled="!history || loading || saving || !note.trim()"
        >
          {{ saving ? "保存中…" : "保存跟进" }}
        </button>
      </div>
    </form>
    <section class="followup-history" aria-label="跟进历史">
      <h3>
        跟进记录
        <span
          >{{ history?.entries.length || 0
          }}{{ history?.limited ? "+" : "" }}</span
        >
      </h3>
      <ol>
        <li v-for="entry in history?.entries" :key="entry.id">
          <header>
            <b>{{ labels[entry.state] }}</b
            ><span>{{ entry.operator }} · {{ date(entry.time) }}</span>
          </header>
          <p>{{ entry.note }}</p>
        </li>
      </ol>
      <p
        v-if="
          history?.legacyNote &&
          (!history.entries.length || history.entries[0]?.state !== 'processed')
        "
      >
        历史处理备注：{{ history.legacyNote }}
      </p>
      <p v-else-if="history && !history.entries.length">暂无跟进记录</p>
      <small v-if="history?.limited">显示最近50条跟进</small>
    </section>
  </dialog>
</template>
