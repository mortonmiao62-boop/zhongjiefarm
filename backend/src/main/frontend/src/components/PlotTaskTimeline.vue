<script setup lang="ts">
import { ref, watch, onActivated, onBeforeUnmount } from "vue";
import { runs, statusName, type AgentRun } from "../api/runs";
import { useUserStore } from "../stores/user";
const props = defineProps<{ plotId: number | null }>();
const emit = defineEmits<{ (e: "phase", phase: string): void }>();
const user = useUserStore(),
  items = ref<AgentRun[]>([]),
  loading = ref(false),
  error = ref("");
let version = 0;
function phase(run: AgentRun) {
  if (run.status === "care_saved") return "清单已保存 · 待自己观察";
  if (run.status === "review_ready") return "待继续观察";
  if (run.status === "completed")
    return run.order?.orderStatus === 2 ? "待现场反馈" : "待巡查 / 可补充记录";
  if (run.status === "awaiting_confirmation") return "观察清单待保存";
  if (run.status === "needs_input") return "待补充信息";
  return statusName(run.status);
}
async function load() {
  const v = ++version;
  items.value = [];
  error.value = "";
  emit("phase", "");
  loading.value = false;
  if (!user.farmer || props.plotId == null) return;
  loading.value = true;
  try {
    const data = await runs.timeline(props.plotId);
    if (v !== version) return;
    if (!Array.isArray(data)) throw new Error("任务列表暂不可用");
    items.value = data;
    emit("phase", data[0] ? phase(data[0]) : "");
  } catch (e) {
    if (v === version) error.value = (e as Error).message;
  } finally {
    if (v === version) loading.value = false;
  }
}
watch([() => props.plotId, () => user.farmer?.farmerId], load, {
  immediate: true,
});
onActivated(load);
onBeforeUnmount(() => {
  version++;
});
</script>
<template>
  <section class="plot-timeline" aria-label="当前地块的任务时间线">
    <div class="timeline-heading">
      <div>
        <span class="eyebrow">OBSERVE · RETURN · REVIEW</span>
        <h3>这块地，走到了哪一步？</h3>
      </div>
      <button class="text-link" :disabled="loading" @click="load">
        刷新任务
      </button>
    </div>
    <p v-if="!user.farmer" class="small-label">
      登录后查看自己地块的诊断、巡查与复核记录。
    </p>
    <p v-else-if="plotId == null" class="small-label">
      示意空地不显示真实地块的任务。请选择一块登记地块。
    </p>
    <p v-else-if="loading" class="small-label" role="status">
      正在读取当前地块任务…
    </p>
    <p v-else-if="error" class="small-label" role="status">{{ error }}</p>
    <p v-else-if="!items.length" class="small-label">
      这块地还没有近期任务，可以从一次观察开始。
    </p>
    <ol v-else>
      <li v-for="run in items" :key="run.id">
        <span class="timeline-dot" :class="run.mode"></span
        ><router-link
          :to="{
            path: '/assistant',
            query:
              run.mode === 'planting'
                ? { mode: 'planting', run: run.id }
                : { run: run.id },
          }"
          ><small
            >{{ new Date(run.createdAt).toLocaleString("zh-CN") }} ·
            {{
              run.mode === "review"
                ? "现场复核"
                : run.mode === "planting"
                  ? "种植规划"
                  : "异常观察"
            }}</small
          ><b>{{
            run.feedback
              ? `${run.feedback.symptomPart} · ${run.feedback.trend}`
              : run.question
          }}</b
          ><span>{{ phase(run) }} ↗</span></router-link
        >
      </li>
    </ol>
    <p v-if="items.length" class="timeline-scope">
      从账号最近200条任务中展示本地块最多30条。复核建议生成不代表问题已解决。
    </p>
  </section>
</template>
<style>
.plot-timeline {
  margin: 20px 22px;
  padding: 22px;
  background: #f6f8f2;
  border: 1px solid #dce4d5;
  border-radius: 12px;
}
.timeline-heading {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 15px;
}
.timeline-heading h3 {
  font: 22px var(--serif);
  color: #42644d;
  margin: 8px 0 18px;
}
.timeline-heading button {
  font-size: 11px;
  flex-shrink: 0;
}
.plot-timeline > ol {
  padding: 0;
  list-style: none;
  max-height: 400px;
  overflow: auto;
}
.plot-timeline li {
  display: flex;
  gap: 12px;
  padding: 13px 0;
  border-top: 1px solid #e1e6db;
}
.timeline-dot {
  width: 9px;
  height: 9px;
  flex-shrink: 0;
  background: #7aa687;
  border-radius: 50%;
  margin-top: 5px;
}
.timeline-dot.review {
  background: #8e89bc;
}
.timeline-dot.planting {
  background: #c6aa65;
}
.plot-timeline li a {
  display: grid;
  gap: 6px;
  text-decoration: none;
  min-width: 0;
}
.plot-timeline li small {
  font-size: 10px;
  color: #819080;
}
.plot-timeline li b {
  font-size: 12px;
  color: #46604c;
  overflow-wrap: anywhere;
}
.plot-timeline li a > span {
  font-size: 11px;
  color: #81936d;
}
.timeline-scope {
  font-size: 10px;
  color: #8c9687;
  margin: 14px 0 0;
}
@media (max-width: 600px) {
  .plot-timeline {
    margin: 16px 12px;
    padding: 17px;
  }
  .timeline-heading h3 {
    font-size: 20px;
  }
}
</style>
