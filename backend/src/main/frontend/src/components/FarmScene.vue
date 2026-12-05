<script setup lang="ts">
import {
  computed,
  nextTick,
  ref,
  shallowRef,
  watch,
  onMounted,
  onBeforeUnmount,
  onActivated,
  onDeactivated,
} from "vue";
import { useFarmStore } from "../stores/farm";
import Icon from "./Icon.vue";
import PageSkeleton from "./PageSkeleton.vue";
import { weatherSource } from "../utils/environment";
import FarmLayerPanel from "./FarmLayerPanel.vue";
import FarmEnvironmentPanel from "./FarmEnvironmentPanel.vue";
import type { FarmWorld, SceneField } from "./farmWorld";
import { runs, type PlantingPreview } from "../api/runs";
import "./sunnyFarm.css";
const farm = useFarmStore();
const props = defineProps<{
  recommendation?: PlantingPreview;
  taskPhase?: string;
  focusKey?: number;
}>();
const emit = defineEmits<{
  (e: "analyze"): void;
  (e: "focus-field", id: number | null): void;
  (e: "recommend", virtual: boolean): void;
}>();
const root = ref<HTMLElement>(),
  stage = ref<HTMLElement>(),
  world = shallowRef<FarmWorld>();
const page = ref(0),
  vacant = ref(false),
  flat = ref(false),
  error = ref(""),
  loading = ref(true);
const preview = ref(""),
  expanded = ref(false),
  motion = ref(!matchMedia("(prefers-reduced-motion: reduce)").matches);
const previewKey = ref(-1);
const detailsOpen = ref(false),
  detailsExpanded = ref(false);
const detailPanel = ref<HTMLElement>();
let warningTimer: ReturnType<typeof setInterval> | undefined;
/** 到期待复查的地块——Agent 复查闭环在 3D 场景中的状态映射。 */
const dueReviewPlots = ref<Set<number>>(new Set());
const dueReviewCount = computed(
  () =>
    farm.plots.filter(
      (p) => dueReviewPlots.value.has(p.plotId) && p.plotStatus === 1,
    ).length,
);
async function refreshDueReviews() {
  try {
    const due = await runs.dueReminders();
    dueReviewPlots.value = new Set(due.map((d) => d.plotId));
  } catch {
    dueReviewPlots.value = new Set();
  }
}
const layer = ref<"crop" | "environment" | "warning" | "planning">("crop");
const layerOptions = [
  { key: "crop", label: "作物" },
  { key: "environment", label: "环境" },
  { key: "warning", label: "预警" },
  { key: "planning", label: "规划" },
] as const;
const layerTitle = computed(
  () =>
    ({
      crop: "作物分布",
      environment: "环境监测",
      warning: "预警处理",
      planning: "种植规划",
    })[layer.value],
);
const warningPlots = computed(() =>
  farm.plots.filter((p) => farm.pending.some((w) => w.plotId === p.plotId)),
);
const planningPlots = computed(() =>
  farm.plots.filter((p) => p.plotStatus !== 1),
);
function changeLayer(value: typeof layer.value) {
  layer.value = value;
  detailsOpen.value = true;
  detailsExpanded.value = true;
  if (value === "planning") choose(planningPlots.value[0]?.plotId ?? -1);
  else if (value === "warning" && warningPlots.value.length)
    choose(warningPlots.value[0]!.plotId);
  else if (vacant.value || !farm.selected) {
    if (farm.plots.length) choose(farm.plots[0]!.plotId);
  }
  void nextTick(() => {
    const content = detailPanel.value?.querySelector(".field-details-scroll");
    if (content) content.scrollTop = 0;
  });
}
const selectedWarnings = computed(() =>
  farm.pending.filter((w) => w.plotId === farm.selectedId),
);
function readingValue(value: unknown, unit: string) {
  return value != null && Number.isFinite(Number(value))
    ? Number(value).toLocaleString() + unit
    : "尚未采集";
}
function closeDetails() {
  detailsOpen.value = false;
  detailsExpanded.value = false;
  void nextTick(() =>
    root.value
      ?.querySelector<HTMLButtonElement>(".field-chip.selected")
      ?.focus({ preventScroll: true }),
  );
}
const lighting = ref<"day" | "sunset">("day");
const hoveredKey = ref<number | null>(null);
const hoveredField = computed(() =>
  fields.value.find((f) => f.key === hoveredKey.value),
);
const fromAgent = computed(
  () =>
    !!props.recommendation &&
    props.recommendation.cropName === preview.value &&
    (props.recommendation.plotId ?? -1) === previewKey.value,
);
function cropOrder(id: number) {
  const name = farm.cropName(id);
  return /番茄|西红柿/.test(name)
    ? 0
    : /小麦/.test(name)
      ? 1
      : /玉米/.test(name)
        ? 2
        : 3;
}
// 3D 场景内置模型只有番茄/小麦/玉米三种，其余作物（如黄瓜）没有对应模型，
// 因此只渲染有模型的在种地块；这是模型能力约束，不再按地块编号硬编码隐藏。
const PLANTABLE_ORDER = [/番茄|西红柿/, /小麦/, /玉米/];
function has3dModel(cropId: number) {
  const name = farm.cropName(cropId);
  return PLANTABLE_ORDER.some((re) => re.test(name));
}
const planted = computed(() => {
  const rows = farm.plots
    .filter((p) => p.plotStatus === 1 && has3dModel(p.cropId))
    .sort((a, b) => cropOrder(a.cropId) - cropOrder(b.cropId));
  return rows;
});
const idlePlots = computed(() => farm.plots.filter((p) => p.plotStatus !== 1));
const emptyPlot = computed(() =>
  props.recommendation && props.recommendation.plotId == null
    ? undefined
    : idlePlots.value[page.value % Math.max(1, idlePlots.value.length)],
);
const pages = computed(() =>
  Math.max(1, idlePlots.value.length, Math.ceil(planted.value.length / 3)),
);
const plots = computed(() => [
  ...planted.value.slice(
    (page.value % Math.max(1, Math.ceil(planted.value.length / 3))) * 3,
    (page.value % Math.max(1, Math.ceil(planted.value.length / 3))) * 3 + 3,
  ),
  ...(emptyPlot.value ? [emptyPlot.value] : []),
]);
const fields = computed<SceneField[]>(() => [
  ...plots.value.map((p) => ({
    key: p.plotId,
    name: p.plotCode,
    crop: farm.crops.find((crop) => crop.cropId === p.cropId)?.cropName || "",
    fallow: p.plotStatus !== 1,
    environment: layer.value === "environment",
    position: p.plotStatus !== 1 ? { x: -8.3, z: 4.1 } : undefined,
    warning: farm.pending.some((w) => w.plotId === p.plotId),
    review: dueReviewPlots.value.has(p.plotId),
    task: p.plotId === farm.selectedId ? props.taskPhase : undefined,
    accent:
      layer.value === "crop" && dueReviewPlots.value.has(p.plotId)
        ? "#c29b43"
        : layer.value === "warning"
          ? farm.pending.some((w) => w.plotId === p.plotId)
            ? "#dc9563"
            : "#b3bda6"
          : layer.value === "environment"
            ? p.plotId === farm.selectedId
              ? "#72b8cb"
              : "#c2d2ce"
            : layer.value === "planning" && p.plotStatus !== 1
              ? "#b5a0d2"
              : undefined,
    badge:
      layer.value === "crop" && dueReviewPlots.value.has(p.plotId)
        ? "待复查 · 到时间看建议是否还适用"
        : layer.value === "warning"
          ? farm.pending.some((w) => w.plotId === p.plotId)
            ? "待关注 · 点击查看预警"
            : "暂无未处理预警"
          : layer.value === "planning"
            ? p.plotStatus !== 1
            ? "休耕地 · 可规划"
            : "种植中 · 保留当前作物"
          : layer.value === "environment"
            ? p.plotId === farm.selectedId && farm.latest
              ? "温度 " +
                readingValue(farm.latest.temperature, "°C") +
                " · 湿度 " +
                readingValue(farm.latest.humidity, "%")
              : "点击读取环境记录"
            : undefined,
  })),
  ...(!emptyPlot.value
    ? [
        {
          key: -1,
          name: "下一季的可能",
          crop: "",
          fallow: true,
          warning: false,
          virtual: true,
          position: { x: -8.3, z: 4.1 },
          accent: layer.value === "planning" ? "#b5a0d2" : undefined,
          badge:
            layer.value === "planning" ? "示意空地 · 点击推荐作物" : undefined,
        },
      ]
    : []),
]);
const selectedKey = computed(() =>
  vacant.value ? -1 : (farm.selectedId ?? -2),
);
const warningCount = computed(
  () => farm.pending.filter((w) => w.plotId === farm.selectedId).length,
);
let disposed = false,
  activated = true,
  initVersion = 0;
let loadObserver: IntersectionObserver | undefined;
async function init() {
  const version = ++initVersion;
  world.value?.dispose();
  world.value = undefined;
  error.value = "";
  loading.value = true;
  try {
    const { createFarmWorld } = await import("./farmWorld");
    if (disposed || version !== initVersion || !stage.value) return;
    world.value = createFarmWorld(
      stage.value,
      choose,
      () => {
        error.value = "三维场景暂时不可用，可以继续通过地块列表查看与分析。";
      },
      (key) => {
        hoveredKey.value = key;
      },
    );
    world.value.lighting(lighting.value);
    world.value.fields(fields.value);
    world.value.select(selectedKey.value);
    if (props.focusKey != null) world.value.select(props.focusKey, true);
    if (preview.value) world.value.preview(preview.value, previewKey.value);
    world.value.active(activated && !flat.value);
    world.value.motion(motion.value);
    world.value.explore(expanded.value);
    if (!props.recommendation) world.value.intro();
  } catch {
    error.value = "当前设备未能加载三维场景，可以使用平面列表查看地块。";
  } finally {
    if (version === initVersion) loading.value = false;
  }
}
function choose(key: number) {
  detailsOpen.value = true;
  if (key === -1) layer.value = "planning";
  emit("focus-field", key === -1 ? null : key);
  vacant.value = key === -1;
  if (key !== -1) void farm.select(key);
  world.value?.select(key, true);
}
watch(
  [
    () => props.focusKey,
    () => fields.value.map((field) => field.key).join(","),
  ],
  ([key]) => {
    if (
      typeof key === "number" &&
      fields.value.some((field) => field.key === key)
    )
      choose(key);
  },
  { immediate: true },
);
function changePage(delta: number) {
  page.value = Math.max(0, Math.min(pages.value - 1, page.value + delta));
}
function updatePreview(crop: string) {
  preview.value = crop;
  previewKey.value = -1;
  world.value?.preview(crop, -1);
}
watch(
  () => props.recommendation,
  async (value) => {
    preview.value = "";
    previewKey.value = -1;
    world.value?.preview("");
    if (!value) return;
    layer.value = "planning";
    detailsOpen.value = true;
    if (value.plotId != null) {
      await farm.select(value.plotId);
      if (props.recommendation !== value) return;
    }
    emit("focus-field", value.plotId);
    vacant.value = value.plotId == null;
    previewKey.value = value.plotId ?? -1;
    preview.value = value.cropName;
    world.value?.preview(value.cropName, previewKey.value);
    world.value?.select(previewKey.value, true);
  },
  { immediate: true },
);
function toggleExpanded() {
  expanded.value = !expanded.value;
  if (expanded.value)
    root.value?.scrollIntoView({
      block: "start",
      behavior: motion.value ? "smooth" : "auto",
    });
}
function escape(e: KeyboardEvent) {
  if (e.key === "Escape") {
    if (expanded.value) expanded.value = false;
    else if (detailsOpen.value) closeDetails();
  }
}
watch(
  () => farm.selectedId,
  (id) => {
    vacant.value = false;
    const i = planted.value.findIndex((p) => p.plotId === id);
    if (i >= 0) page.value = Math.floor(i / 3);
    else {
      const idleIndex = idlePlots.value.findIndex((p) => p.plotId === id);
      if (idleIndex >= 0) page.value = idleIndex;
    }
    world.value?.select(id ?? -2);
  },
);
watch(fields, (value) => {
  world.value?.fields(value);
  world.value?.select(selectedKey.value);
});
watch(pages, (n) => {
  page.value = Math.min(page.value, n - 1);
});
watch(flat, (value) => {
  world.value?.active(activated && !value);
  expanded.value = false;
});
watch(expanded, (value) => world.value?.explore(value));
watch(lighting, (value) => world.value?.lighting(value));
watch(motion, (value) => world.value?.motion(value));
onMounted(() => {
  void refreshDueReviews();
  loadObserver = new IntersectionObserver(
    (entries) => {
      if (entries.some((entry) => entry.isIntersecting)) {
        loadObserver?.disconnect();
        void init();
      }
    },
    { rootMargin: "200px" },
  );
  if (root.value) loadObserver.observe(root.value);
  document.addEventListener("keydown", escape);
});
onActivated(() => {
  activated = true;
  void farm.refreshWarnings();
  void refreshDueReviews();
  clearInterval(warningTimer);
  warningTimer = setInterval(() => {
    if (!document.hidden) void farm.refreshWarnings();
  }, 30000);
  if (props.focusKey == null && !props.recommendation) {
    detailsOpen.value = false;
    layer.value = "crop";
    world.value?.overview();
  }
  world.value?.active(!flat.value);
});
onDeactivated(() => {
  activated = false;
  clearInterval(warningTimer);
  world.value?.active(false);
});
onBeforeUnmount(() => {
  clearInterval(warningTimer);
  loadObserver?.disconnect();
  disposed = true;
  ++initVersion;
  world.value?.dispose();
  document.removeEventListener("keydown", escape);
});
</script>
<template>
  <div
    ref="root"
    class="sunny-farm"
    :class="{ expanded, 'flat-mode': flat, 'inspector-open': detailsOpen }"
    :data-lighting="lighting"
  >
    <div class="farm-toolbar">
      <span class="world-badge"
        ><i></i> 我的农田 <b>{{ flat ? "地块列表" : "3D" }}</b></span
      >
      <div class="farm-toolbar-actions">
        <div
          v-if="!flat"
          class="scene-lighting"
          role="group"
          aria-label="场景展示光照"
        >
          <button :aria-pressed="lighting === 'day'" @click="lighting = 'day'">
            晴日
          </button>
          <button
            :aria-pressed="lighting === 'sunset'"
            @click="lighting = 'sunset'"
          >
            暖夕
          </button>
        </div>
        <button :aria-pressed="motion" @click="motion = !motion">
          {{ motion ? "暂停动效" : "开启动效" }}</button
        ><button :aria-pressed="expanded" @click="toggleExpanded">
          {{ expanded ? "退出漫游 · Esc" : "进入漫游 ↗" }}
        </button>
      </div>
    </div>
    <div class="scene-layers" role="group" aria-label="农场数据图层">
      <button
        v-for="option in layerOptions"
        :key="option.key"
        :aria-pressed="layer === option.key"
        @click="changeLayer(option.key)"
      >
        {{ option.label }}
      </button>
      <span>{{
        layer === "environment"
          ? "点击地块读取记录，非实时传感器"
          : layer === "warning"
            ? "橙色标记表示有待关注预警"
            : layer === "planning"
              ? "空地试种与推荐方案预览"
              : dueReviewCount
                ? `金色标记 · ${dueReviewCount} 块田到期待复查`
                : "点击田块查看"
      }}</span>
    </div>
    <div
      v-if="layer === 'crop' && dueReviewCount"
      class="review-legend"
      role="status"
    >
      <span class="review-legend-dot" aria-hidden="true"></span>
      <span
        ><b>{{ dueReviewCount }} 块田到期待复查</b> · 金色边框表示上次建议需要按当前情况重新确认</span
      >
    </div>
    <div v-if="!flat" class="scene-intro">
      <span class="scene-kicker">A SUNNY DAY ON YOUR FARM</span>
      <h3>{{ layer === "crop" ? "把生长，看得更近。" : layerTitle }}</h3>
      <p>
        {{
          layer === "crop"
            ? "田埂之间，每一季都有新的可能。"
            : layer === "environment"
              ? "查看当前地块的采样记录与变化趋势。"
              : layer === "warning"
                ? "先找到需要关注的田块，再核实原因与下一步。"
                : "选择休耕地或示意空地，比较下一季的可能。"
        }}
      </p>
      <p v-if="!vacant && taskPhase" class="scene-task-phase">
        当前地块任务 · {{ taskPhase }}
      </p>
    </div>
    <div
      class="farm-workspace"
      :class="{
        'has-details': detailsOpen,
        'details-expanded': detailsExpanded,
      }"
    >
      <div class="farm-viewport" :class="{ hidden: flat }">
        <div class="scene-gesture" aria-hidden="true">
          ↔ 拖动旋转 · 点击田块
        </div>
        <div class="scene-sun" aria-hidden="true"></div>
        <div ref="stage" class="three-stage" :aria-busy="loading"></div>
        <div v-if="loading" class="scene-fallback" role="status">
          <PageSkeleton kind="scene" />
        </div>
        <div v-if="error" class="scene-fallback" role="status">
          <p>{{ error }}</p>
          <button @click="flat = true">查看平面列表</button
          ><button @click="init">重试 3D</button>
        </div>
      </div>
      <aside
        v-if="detailsOpen"
        ref="detailPanel"
        class="field-details"
        aria-label="地块详情"
      >
        <header class="field-details-header">
          <span
            >{{ layerTitle }}
            <small>{{
              vacant ? "规划空间" : farm.demo ? "演示数据" : "当前账号"
            }}</small></span
          >
          <button aria-label="关闭地块详情" @click="closeDetails">✕</button>
        </header>
        <button
          class="drawer-toggle"
          :aria-expanded="detailsExpanded"
          @click="detailsExpanded = !detailsExpanded"
        >
          {{ detailsExpanded ? "收起详情 ↓" : "展开详情 ↑" }}
        </button>
        <div
          :key="String(selectedKey) + '-' + layer"
          class="field-details-scroll"
          tabindex="0"
          aria-label="地块详情内容"
        >
          <FarmLayerPanel
            v-if="layer !== 'crop'"
            :layer="layer"
            :virtual-only="!!recommendation && recommendation.plotId == null"
            @choose="choose"
          />
          <div
            v-if="vacant && layer === 'planning'"
            class="scene-selection vacant-selection"
          >
            <div>
              <span class="selection-eyebrow">PLAN SOMETHING NEW</span>
              <h3>给下一季，留一点想象。</h3>
              <p>
                示意预留地尚未绑定真实地块。选择作物可查看外观，适种条件请交给助手进一步核实。
              </p>
              <div
                v-if="!recommendation"
                class="preview-crops"
                aria-label="空地种植预览"
              >
                <button
                  v-for="crop in ['番茄', '小麦', '玉米']"
                  :key="crop"
                  :aria-pressed="preview === crop"
                  @click="updatePreview(crop)"
                >
                  {{ crop }}</button
                ><button v-if="preview" @click="updatePreview('')">
                  清空预览
                </button>
              </div>
              <small v-if="preview" class="preview-note"
                >规划预览 · {{ preview }} · 尚未保存为种植记录</small
              >
            </div>
            <button class="farm-action" @click="$emit('recommend', true)">
              让助手推荐作物 ↗
            </button>
          </div>
          <div v-else-if="!vacant && farm.selected" class="scene-selection">
            <div v-if="!farm.demo" class="field-record-actions">
              <router-link
                class="button primary"
                :to="{
                  path: '/fields',
                  query: { plot: String(farm.selected.plotId), tab: 'record' },
                }"
                >记一笔农事</router-link
              ><router-link
                class="button secondary"
                :to="{
                  path: '/fields',
                  query: { plot: String(farm.selected.plotId), tab: 'profile' },
                }"
                >编辑田块</router-link
              >
            </div>
            <div>
              <span class="selection-eyebrow"
                >FIELD IN FOCUS /
                {{ farm.selected.plotStatus === 1 ? "种植中" : "休耕中" }}</span
              >
              <span
                class="field-portrait"
                aria-hidden="true"
                :data-crop="cropOrder(farm.selected.cropId)"
                ><Icon name="leaf" :size="28"
              /></span>
              <h3>{{ farm.selected.plotCode }}</h3>
              <p>
                {{
                  farm.selected.plotStatus === 1
                    ? farm.cropName(farm.selected.cropId)
                    : "休耕地"
                }}
              </p>
              <p>
                {{ farm.selected.plotArea }} 亩 <span>·</span>
                {{ farm.selected.soilType || "土壤信息待补充" }} <span>·</span>
                <router-link
                  :to="{
                    path: '/data',
                    query: { plot: farm.selectedId, warnings: '1' },
                  }"
                  class="text-link"
                  :class="{ attention: warningCount }"
                  >{{
                    warningCount
                      ? `${warningCount} 条待关注预警`
                      : "暂无未处理预警"
                  }}</router-link
                >
              </p>
            </div>
            <button
              v-if="layer === 'crop' || layer === 'planning'"
              class="farm-action"
              @click="
                farm.selected.plotStatus !== 1
                  ? $emit('recommend', false)
                  : changeLayer('environment')
              "
            >
              {{ farm.selected.plotStatus !== 1 ? "推荐作物 ↗" : "农田数据 →" }}
            </button>
            <button
              v-if="
                layer === 'environment' ||
                layer === 'warning' ||
                layer === 'crop'
              "
              class="farm-action"
              @click="$emit('analyze')"
            >
              问助手 ↗
            </button>
            <p v-if="layer === 'planning' && farm.selected.plotStatus === 1">
              当前地块正在种植。请从上方选择休耕地或示意空地开展规划。
            </p>
          </div>

          <FarmEnvironmentPanel
            v-if="layer === 'environment' && !vacant && farm.selected"
            compact
          />
          <section
            v-if="layer === 'crop' && !vacant && farm.selected"
            class="scene-quick-data"
          >
            <span
              >气温
              <b>{{ readingValue(farm.latest?.temperature, "°C") }}</b></span
            >
            <span
              >空气湿度
              <b>{{ readingValue(farm.latest?.humidity, "%") }}</b></span
            >
            <span
              >光照
              <b>{{ readingValue(farm.latest?.lightVal, " lx") }}</b></span
            >
            <span
              >降雨
              <b>{{ readingValue(farm.latest?.rainfall, " mm") }}</b></span
            >
            <router-link to="/data">农田数据 ↗</router-link>
            <small>{{ weatherSource(farm.latest) }}</small>
          </section>
          <section v-if="layer === 'warning' && !vacant" class="field-alerts">
            <h4>
              待关注预警 <b>{{ selectedWarnings.length }}</b>
            </h4>
            <p v-if="!selectedWarnings.length">
              {{
                farm.error ? "预警信息可能不完整，请稍后重试" : "暂无未处理预警"
              }}
            </p>
            <article v-for="warning in selectedWarnings" :key="warning.warnId">
              <strong>{{ warning.warnKind }}</strong>
              <p>
                记录值 {{ warning.realVal ?? "—" }} · 触发阈值
                {{ warning.triggerVal ?? "—" }}
              </p>
            </article>
            <p v-if="taskPhase" class="field-task-status">
              当前任务 · {{ taskPhase }}
            </p>
          </section>
          <p v-if="vacant" class="field-planning-note">
            外观预览不会执行种植。让助手核实土壤、季节和用水条件后，可比较推荐方案并保存规划。
          </p>
          <slot v-if="!vacant && layer !== 'environment'" name="timeline" />
        </div>
      </aside>
    </div>
    <div v-if="!flat" class="scene-footer">
      <div class="scene-map-note">布局与作物为示意 · 不代表实测长势</div>
      <div class="scene-navigation" role="group" aria-label="农田视角控制">
        <div class="scene-zoom-controls" role="group" aria-label="缩放">
          <button aria-label="缩小农场" @click="world?.zoom(1.16)">−</button
          ><button aria-label="放大农场" @click="world?.zoom(0.86)">＋</button>
        </div>
        <div class="scene-view-controls">
          <button @click="world?.overhead()">俯视</button
          ><button
            :disabled="!fields.some((f) => f.key === selectedKey)"
            @click="world?.select(selectedKey, true)"
          >
            聚焦地块</button
          ><button
            @click="
              layer = 'crop';
              world?.overview();
            "
          >
            全景</button
          ><button @click="world?.intro()">导览</button>
        </div>
      </div>
      <div class="scene-hover-info" aria-live="polite">
        {{
          hoveredField
            ? hoveredField.name +
              " · " +
              (hoveredField.virtual
                ? "点击规划下一季"
                : hoveredField.fallow
                  ? "休耕中 · 点击查看"
                  : hoveredField.crop + " · 点击查看")
            : "点击田块查看"
        }}
      </div>
      <span class="scene-hint">{{
        expanded
          ? "拖动旋转 · 滚轮缩放 · Esc 退出"
          : "拖动旋转 · Ctrl + 滚轮缩放"
      }}</span>
    </div>
    <div class="field-browser">
      <div v-if="preview" class="agent-preview-notice" role="status">
        <div>
          <b
            >{{ fromAgent ? "Agent 推荐预览" : "外观试种预览" }} ·
            {{ preview }}</b
          ><small
            >{{ previewKey === -1 ? "示意预留地" : "绑定的真实休耕地" }} ·
            {{
              fromAgent && recommendation?.saved
                ? "规划备忘已保存，尚未执行种植"
                : "仅预览外观，未更改地块登记"
            }}</small
          >
        </div>
        <router-link
          v-if="fromAgent && recommendation"
          class="text-link"
          :to="{
            path: '/assistant',
            query: { mode: 'planting', run: recommendation.runId },
          }"
          >返回推荐卡片 / 保存规划 ↗</router-link
        >
      </div>
      <div class="browser-heading">
        <span
          >田块 <small>{{ planted.length }} 块种植田 · 1 块空地</small></span
        ><button :aria-pressed="flat" @click="flat = !flat">
          {{ flat ? "返回 3D 场景" : "平面列表" }}
        </button>
      </div>
      <div class="field-chips" :class="{ 'as-grid': flat }">
        <button
          v-for="(p, i) in plots"
          :key="p.plotId"
          class="field-chip"
          :data-crop="p.plotStatus === 1 ? cropOrder(p.cropId) : 3"
          :class="{ selected: !vacant && farm.selectedId === p.plotId }"
          :aria-label="'选择' + p.plotCode"
          :aria-pressed="!vacant && farm.selectedId === p.plotId"
          @click="choose(p.plotId)"
        >
          <i
            :class="{
              wheat: /麦/.test(farm.cropName(p.cropId)),
              corn: /玉米/.test(farm.cropName(p.cropId)),
              fallow: p.plotStatus !== 1,
            }"
          ></i
          ><span
            ><small
              >{{ String(page * 3 + i + 1).padStart(2, "0") }} /
              {{
                p.plotStatus === 1 ? farm.cropName(p.cropId) : "休耕地"
              }}</small
            ><strong>{{ p.plotCode }}</strong></span
          ><b
            v-if="farm.pending.some((w) => w.plotId === p.plotId)"
            class="chip-alert"
            aria-label="有待关注预警"
            >!</b
          >
        </button>
        <button
          v-if="!emptyPlot"
          class="field-chip vacant-chip"
          :class="{ selected: vacant }"
          :aria-pressed="vacant"
          aria-label="查看示意预留空地"
          @click="choose(-1)"
        >
          <i>＋</i
          ><span
            ><small>规划空间 / 示意</small
            ><strong>下一季，种点什么？</strong></span
          >
        </button>
      </div>
      <div v-if="pages > 1" class="field-pagination">
        <button :disabled="page === 0" @click="changePage(-1)">上一组</button
        ><span>{{ page + 1 }} / {{ pages }}</span
        ><button :disabled="page === pages - 1" @click="changePage(1)">
          下一组
        </button>
      </div>
    </div>
  </div>
</template>
