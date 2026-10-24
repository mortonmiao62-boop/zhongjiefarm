<script setup lang="ts">
import { computed, ref, watch } from "vue";
import { useRouter, useRoute } from "vue-router";
import { useFarmStore } from "../stores/farm";
import Icon from "../components/Icon.vue";
import PlotTaskTimeline from "../components/PlotTaskTimeline.vue";
import FarmScene from "../components/FarmScene.vue";
import EnvironmentChart from "../components/EnvironmentChart.vue";
import PlantingComparison from "../components/PlantingComparison.vue";
import { runs, type AgentRun, type PlantingPreview } from "../api/runs";
import { useUserStore } from "../stores/user";
import { http } from "../api/client";
import type { Plot } from "../stores/farm";
defineEmits<{ (e: "login"): void }>();
const farm = useFarmStore(),
  router = useRouter(),
  route = useRoute(),
  user = useUserStore();
const focusedPlot = ref<number | null>(farm.selectedId ?? null),
  taskPhase = ref("");
const focusKey = computed(() => {
  const id = Number(route.query.plot);
  return Number.isSafeInteger(id) &&
    farm.plots.some((plot) => plot.plotId === id)
    ? id
    : undefined;
});
watch(
  () => farm.selectedId,
  (id) => {
    focusedPlot.value = id ?? null;
    taskPhase.value = "";
  },
);
const comparisonRun = ref<AgentRun>();
const recommendation = ref<PlantingPreview>(),
  previewError = ref("");
let previewVersion = 0;
watch(
  [
    () => route.query.previewRun,
    () => route.query.crop,
    () => user.farmer?.farmerId,
    () => farm.loading,
    () =>
      farm.plots
        .map((p) => `${p.plotId}:${p.plotStatus}:${p.cropId}`)
        .join("|"),
  ],
  async () => {
    const version = ++previewVersion;
    recommendation.value = undefined;
    comparisonRun.value = undefined;
    previewError.value = "";
    if (route.path !== "/" || typeof route.query.previewRun !== "string")
      return;
    if (!user.farmer) {
      previewError.value = "请先登录原账号，再加载这份推荐的 3D 预览。";
      return;
    }
    if (farm.loading) return;
    try {
      const run = await runs.get(route.query.previewRun);
      if (version !== previewVersion || route.path !== "/") return;
      if (
        run.mode !== "planting" ||
        !["planting_review", "planting_saved"].includes(run.status)
      )
        throw new Error("该任务没有可预览的种植建议，请回到助手完成分析。");
      const crop = run.planting?.candidates.find(
        (c) => String(c.cropId) === route.query.crop,
      );
      if (!crop) throw new Error("这不是该任务推荐的候选作物。");
      if (
        run.plotId != null &&
        !farm.plots.some((p) => p.plotId === run.plotId && p.plotStatus === 0)
      )
        throw new Error(
          "推荐绑定的休耕地当前不可用，或已进入种植状态，请重新分析。",
        );
      if (run.plotId != null) {
        const fresh = await http.get<Plot[]>(
          `/wxapi/plot/my/${user.farmer!.farmerId}`,
        );
        if (version !== previewVersion || route.path !== "/") return;
        if (!fresh.some((p) => p.plotId === run.plotId && p.plotStatus === 0))
          throw new Error(
            "推荐绑定的休耕地当前不可用，或已进入种植状态，请重新分析。",
          );
      }
      comparisonRun.value = run;
      recommendation.value = {
        runId: run.id,
        cropId: crop.cropId,
        cropName: crop.cropName,
        plotId: run.plotId,
        saved:
          run.status === "planting_saved" &&
          run.planting?.selectedCropId === crop.cropId,
      };
    } catch (e) {
      if (version === previewVersion) previewError.value = (e as Error).message;
    }
  },
  { immediate: true },
);
const plotWarnings = computed(() =>
  farm.pending.filter((w) => w.plotId === farm.selectedId),
);
function ask(text: string) {
  router.push({
    path: "/assistant",
    query: { q: text, plot: farm.selectedId?.toString() },
  });
}
function format(value: number | undefined, digits = 1) {
  return value == null ? "—" : Number(value).toFixed(digits);
}
function recommend(virtual: boolean) {
  router.push({
    path: "/assistant",
    query: {
      mode: "planting",
      target: virtual ? "virtual" : String(farm.selectedId),
    },
  });
}
</script>
<template>
  <div class="overview page-enter">
    <section class="page-heading">
      <div>
        <span class="eyebrow">YOUR FIELD, IN FOCUS</span>
        <h1>今天，田里怎么样？<span class="heading-dot">.</span></h1>
        <p>看见生长的细节，让下一步更有把握。</p>
      </div>
      <button
        class="button primary"
        @click="ask('帮我梳理今天需要优先关注的地块，说明依据和建议。')"
      >
        <Icon name="spark" :size="17" /> 与农事助手聊聊
        <Icon name="arrow" :size="17" />
      </button>
    </section>
    <div v-if="farm.demo" class="demo-strip">
      <Icon name="book" :size="16" /><span
        >你正在探索示例农田。环境记录与预警仅用于体验。</span
      ><button @click="$emit('login')">
        连接我的农田 <Icon name="arrow" :size="14" />
      </button>
    </div>
    <div v-if="farm.error" class="error-banner" role="alert">
      {{ farm.error }} <button @click="farm.load">重新加载</button>
    </div>
    <div v-if="previewError" class="error-banner" role="alert">
      {{ previewError }}
    </div>
    <section class="overview-grid">
      <div class="field-panel">
        <div class="panel-heading">
          <div>
            <span class="eyebrow">MY FIELDS</span>
            <h2>一方田地，万物生长</h2>
          </div>
          <span class="small-label"
            >{{ farm.plots.length }} 块地 · {{ farm.area }} 亩</span
          >
        </div>
        <PlantingComparison
          v-if="comparisonRun && recommendation"
          :run="comparisonRun"
          :crop-id="recommendation.cropId"
          @select="
            router.replace({
              path: '/',
              query: { previewRun: comparisonRun.id, crop: String($event) },
            })
          "
        />
        <FarmScene
          :focus-key="focusKey"
          :recommendation="recommendation"
          :task-phase="taskPhase"
          @focus-field="
            focusedPlot = $event;
            taskPhase = '';
          "
          @recommend="recommend"
          @analyze="
            ask('分析这块地的环境变化和未处理预警，给出下一步观察建议。')
          "
        >
          <template #timeline>
            <PlotTaskTimeline
              :plot-id="focusedPlot"
              @phase="taskPhase = $event"
            />
          </template>
        </FarmScene>
        <div class="field-legend">
          <span><i class="legend-dot green"></i> 种植地块</span
          ><span><i class="legend-dot gold"></i> 待关注预警</span
          ><span class="legend-note">{{
            farm.demo ? "示例农田 · 三种作物" : "当前账号的农田"
          }}</span>
        </div>
      </div>
      <aside class="daily-brief">
        <div class="brief-top">
          <span class="eyebrow">A LITTLE HELP FROM AI</span
          ><Icon name="spark" :size="24" />
        </div>
        <h2>土地的信号，<br />一起读懂。</h2>
        <p class="brief-intro">把数据交给助手，<br />把时间留给生长。</p>
        <div class="brief-rule"></div>
        <div class="brief-status">
          <span class="status-count">{{
            String(farm.pending.length).padStart(2, "0")
          }}</span
          ><span
            >条待关注预警<br /><small>{{
              farm.demo ? "来自示例农田记录" : "来自你的预警记录"
            }}</small></span
          >
        </div>
        <p class="brief-detail">
          {{
            farm.pending.length
              ? "先看看异常出在哪里，再决定如何处理。"
              : "从地块近况开始，和助手讨论下一步农事。"
          }}
        </p>
        <button
          class="button brief-button"
          @click="
            ask('查看我的未处理预警，按紧急程度排序，并说明还需要确认的信息。')
          "
        >
          {{ farm.pending.length ? "让助手分析预警" : "查看农田近况"
          }}<Icon name="arrow" :size="18" /></button
        ><span class="brief-footnote">先了解，再行动。</span>
      </aside>
    </section>
    <section v-if="farm.plots.length" class="field-detail-section">
      <div class="section-line">
        <h2>走近一块田 <span>FIELD NOTES</span></h2>
        <label class="field-select"
          ><Icon name="pin" :size="15" /><select
            :value="farm.selectedId"
            aria-label="选择地块"
            @change="
              farm.select(Number(($event.target as HTMLSelectElement).value))
            "
          >
            <option v-for="p in farm.plots" :key="p.plotId" :value="p.plotId">
              {{ p.plotCode }}
            </option>
          </select></label
        >
      </div>
      <div class="detail-grid">
        <div class="plot-summary">
          <div class="plot-summary-head">
            <span class="crop-label"
              ><Icon name="leaf" :size="17" />{{
                farm.selected ? farm.cropName(farm.selected.cropId) : "作物"
              }}</span
            ><span
              class="status-label"
              :class="{ warning: plotWarnings.length }"
              ><i></i
              >{{ plotWarnings.length ? "有待关注项" : "暂无未处理预警" }}</span
            >
          </div>
          <h3>{{ farm.selected?.plotCode }}</h3>
          <p class="plot-meta">
            {{ farm.selected?.plotArea }} 亩 <span>/</span>
            {{ farm.selected?.soilType || "土壤信息待补充" }} <span>/</span>
            {{ farm.selected?.plotStatus === 1 ? "种植中" : "休耕中" }}
          </p>
          <div
            class="metrics"
            :key="`${farm.selectedId}-${farm.latest?.simTime}`"
          >
            <div>
              <span><Icon name="temp" :size="15" />温度</span
              ><b>{{ format(farm.latest?.temperature) }}<small>℃</small></b>
            </div>
            <div>
              <span><Icon name="drop" :size="15" />空气湿度</span
              ><b>{{ format(farm.latest?.humidity, 0) }}<small>%</small></b>
            </div>
          </div>
          <button
            class="text-link"
            @click="
              ask('分析这块地的环境变化和未处理预警，给出下一步观察建议。')
            "
          >
            请助手看看这块田 <Icon name="arrow" :size="16" />
          </button>
        </div>
        <div class="chart-panel">
          <EnvironmentChart :readings="farm.readings" />
          <div class="chart-foot">
            <span>{{
              farm.demo ? "示例记录 · 24 小时" : "最近 24 小时 · 环境记录"
            }}</span
            ><span>{{
              farm.demo ? "固定演示数据" : "现有气象模块，可能包含模拟数据"
            }}</span>
          </div>
          <p v-if="farm.readingError" class="error" role="alert">
            {{ farm.readingError }}
            <button class="text-link" @click="farm.select(farm.selectedId!)">
              重试
            </button>
          </p>
        </div>
      </div>
    </section>
    <section class="next-steps">
      <router-link to="/diagnose"
        ><span class="step-icon"><Icon name="camera" :size="22" /></span>
        <div>
          <span class="eyebrow">SEE THE SIGNS</span>
          <h3>叶片不太对劲？拍张照看看。</h3>
          <p>上传作物照片，获取症状分析与观察建议。</p>
        </div>
        <Icon name="arrow" /></router-link
      ><button
        @click="ask('帮我生成种植计划。请先询问缺少的信息，并说明方案依据。')"
      >
        <span class="step-icon"><Icon name="book" :size="22" /></span>
        <div>
          <span class="eyebrow">PLAN THE NEXT STEP</span>
          <h3>下一步农事，和助手一起安排。</h3>
          <p>结合地块情况，整理一份适合你的种植方案。</p>
        </div>
        <Icon name="arrow" />
      </button>
    </section>
  </div>
</template>

<style scoped>
.overview-grid {
  grid-template-columns: minmax(0, 1fr);
}
.daily-brief {
  display: grid;
  grid-template-columns: 1.1fr 1fr 1fr;
  align-items: center;
  gap: 18px;
  padding: 24px;
  background: linear-gradient(110deg, #edf5ee, #f6f3e2);
  border-color: #dce7d8;
  border-radius: 12px;
}
.brief-top {
  grid-column: 1;
  grid-row: 1;
}
.daily-brief h2 {
  grid-column: 1;
  grid-row: 2;
}
.daily-brief .brief-status {
  grid-column: 2;
  grid-row: 1 / 3;
}
.daily-brief .brief-detail {
  grid-column: 3;
  grid-row: 1;
}
.daily-brief .brief-button {
  grid-column: 3;
  grid-row: 2;
  margin: 0;
  background: #fffaf0;
  border-color: #dfd4b6;
}
.daily-brief .status-count {
  color: #c1804c;
}
.daily-brief h2 {
  font-size: 26px;
  margin: 0;
}
.brief-intro,
.brief-rule,
.brief-footnote {
  display: none;
}
.daily-brief .brief-status {
  margin: 0;
}
.daily-brief .brief-detail {
  margin: 0;
}
@media (max-width: 700px) {
  .daily-brief {
    grid-template-columns: 1fr 1fr;
    gap: 16px;
  }
  .daily-brief h2 {
    font-size: 22px;
  }
  .daily-brief .brief-button {
    grid-column: 1 / -1;
    grid-row: 3;
  }
  .daily-brief .brief-detail {
    display: none;
  }
}
</style>
