<script setup lang="ts">
import {
  computed,
  ref,
  watch,
  onActivated,
  onDeactivated,
  onBeforeUnmount,
} from "vue";
import { useRouter, useRoute } from "vue-router";
import { useFarmStore } from "../stores/farm";

import FarmScene from "../components/FarmScene.vue";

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
const due = ref<Awaited<ReturnType<typeof runs.dueReminders>>>([]),
  reminderError = ref(false);
let reminderVersion = 0,
  reminderTimer: ReturnType<typeof setInterval> | undefined;
async function loadReminders() {
  const v = ++reminderVersion;
  if (route.path !== "/" || !user.farmer) return;
  try {
    const rows = await runs.dueReminders();
    if (v === reminderVersion) {
      due.value = rows || [];
      reminderError.value = false;
    }
  } catch {
    if (v === reminderVersion) reminderError.value = true;
  }
}
watch(
  [() => route.path, () => user.farmer?.farmerId],
  () => {
    due.value = [];
    reminderError.value = false;
    reminderVersion++;
    void loadReminders();
  },
  { immediate: true },
);
onActivated(() => {
  clearInterval(reminderTimer);
  reminderTimer = setInterval(() => {
    if (!document.hidden) void loadReminders();
  }, 60000);
});
onDeactivated(() => clearInterval(reminderTimer));
onBeforeUnmount(() => {
  reminderVersion++;
  clearInterval(reminderTimer);
});
watch(
  [() => route.path, () => farm.loading, () => farm.plots.length],
  () => {
    if (
      route.path === "/" &&
      !farm.loading &&
      !farm.error &&
      !farm.plots.length &&
      !route.query.previewRun
    )
      void router.replace({
        path: "/fields",
        query: { new: "1", tab: "profile", onboarding: "1" },
      });
  },
  { immediate: true },
);

const focusKey = computed(() => {
  const id = Number(route.query.plot);
  return Number.isSafeInteger(id) &&
    farm.plots.some((plot) => plot.plotId === id)
    ? id
    : undefined;
});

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

function ask(text: string) {
  router.push({
    path: "/assistant",
    query: { q: text, plot: farm.selectedId?.toString() },
  });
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
  <div class="overview scene-home page-enter">
    <router-link
      v-if="due.length"
      class="due-reminder"
      :to="{
        path: '/assistant',
        query: { run: due[0].id, plot: String(due[0].plotId) },
      }"
      >{{ due.length }} 项站内复查已到期 · {{ due[0].plotCode }} ↗</router-link
    >
    <button v-else-if="reminderError" class="text-link" @click="loadReminders">
      复查提醒暂不可用 · 重试
    </button>
    <div v-if="farm.error" class="error-banner" role="alert">
      {{ farm.error }} <button @click="farm.load">重试</button>
    </div>
    <div v-if="previewError" class="error-banner" role="alert">
      {{ previewError }}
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
      v-if="farm.plots.length"
      :focus-key="focusKey"
      :recommendation="recommendation"
      @recommend="recommend"
      @analyze="ask('结合这块地的情况，告诉我下一步先做什么。')"
    />
  </div>
</template>
<style>
.due-reminder {
  display: block;
  margin: 0 0 12px;
  padding: 12px 16px;
  border-left: 3px solid #b69b61;
  background: #f6efdc;
  border-radius: 8px;
  color: #6a592f;
  font-size: 13px;
}
.scene-home .scene-intro,
.scene-home .selection-eyebrow {
  display: none;
}
.scene-home .three-stage {
  min-height: min(65vh, 740px);
}
.scene-home .scene-layer-tabs > span {
  display: none;
}
.scene-home .scene-selection h3 {
  font-size: 21px;
}
.scene-home .farm-workspace {
  min-height: 520px;
}
@media (max-width: 700px) {
  .scene-home .three-stage {
    min-height: 58vh;
  }
  .scene-home .farm-workspace {
    min-height: 0;
  }
}
</style>
