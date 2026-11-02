<script setup lang="ts">
import { ref, watch, onBeforeUnmount } from "vue";
import { adminRequest } from "../api/admin";
const props = defineProps<{ plotId: number; updatedAt?: number }>();
function restoreSummary(event: Event) {
  const element = event.currentTarget as HTMLElement;
  if (
    !element.hasAttribute("open") &&
    !element.parentElement?.querySelector("details[open]")
  )
    element.closest(".detail-panel")?.scrollTo({ top: 0 });
}
interface Detail {
  plotId: number;
  growthStage: string | null;
  conditionsUpdatedAt: number | null;
  records: {
    id: number;
    stage: string;
    description: string;
    time: string | null;
  }[];
  latestAgent: {
    question: string;
    answer: string;
    status: string;
    updatedAt: number;
    partial: boolean;
  } | null;
}
const detail = ref<Detail>(),
  loading = ref(false),
  error = ref("");
let controller: AbortController | undefined,
  version = 0;
function date(value: string | number | null) {
  return value
    ? new Date(value).toLocaleString("zh-CN", {
        timeZone: "Asia/Shanghai",
        month: "2-digit",
        day: "2-digit",
        hour: "2-digit",
        minute: "2-digit",
        hour12: false,
      })
    : "时间未填写";
}
async function load() {
  const current = ++version,
    id = props.plotId;
  controller?.abort();
  controller = new AbortController();
  error.value = "";
  loading.value = true;
  if (detail.value?.plotId !== id) detail.value = undefined;
  try {
    const result = await adminRequest<Detail>(`/fields/${id}`, {
      signal: controller.signal,
    });
    if (current === version) detail.value = result;
  } catch (e) {
    if (current === version)
      error.value = e instanceof Error ? e.message : "田块资料读取失败";
  } finally {
    if (current === version) loading.value = false;
  }
}
watch(() => [props.plotId, props.updatedAt], load, { immediate: true });
onBeforeUnmount(() => {
  version++;
  controller?.abort();
});
</script>
<template>
  <section class="admin-field-context" aria-label="田块种植资料">
    <p v-if="loading && !detail" class="detail-loading" role="status">
      读取种植资料…
    </p>
    <p v-if="error" class="detail-request-error">
      {{ error }} <button @click="load">重试资料</button>
    </p>
    <template v-if="detail">
      <p class="admin-stage">
        生育期 <b>{{ detail.growthStage || "未填写" }}</b
        ><small v-if="detail.growthStage"
          >农户自报 · {{ date(detail.conditionsUpdatedAt) }}</small
        >
      </p>
      <details class="admin-detail-section" @toggle="restoreSummary">
        <summary>
          最近农事
          <span>{{
            detail.records.length ? detail.records.length + "条" : "暂无"
          }}</span>
        </summary>
        <ol v-if="detail.records.length">
          <li v-for="record in detail.records" :key="record.id">
            <header>
              <b>{{ record.stage }}</b
              ><time>{{ date(record.time) }}</time>
            </header>
            <p>{{ record.description || "未填写描述" }}</p>
          </li>
        </ol>
        <p v-else class="detail-empty">暂无当前作物的农事记录</p>
      </details>
      <details class="admin-detail-section" @toggle="restoreSummary">
        <summary>
          最近 Agent 建议
          <span>{{ detail.latestAgent ? "查看" : "暂无" }}</span>
        </summary>
        <template v-if="detail.latestAgent"
          ><small class="detail-advice-origin"
            >AI 建议，需结合现场核实 ·
            {{ date(detail.latestAgent.updatedAt) }}</small
          >
          <h4>{{ detail.latestAgent.question }}</h4>
          <p class="detail-advice-text">{{ detail.latestAgent.answer }}</p>
          <small v-if="detail.latestAgent.partial"
            >内容较长，仅显示前6000字</small
          ></template
        >
        <p v-else class="detail-empty">近100次任务内暂无当前作物的可用建议</p>
      </details>
    </template>
  </section>
</template>
