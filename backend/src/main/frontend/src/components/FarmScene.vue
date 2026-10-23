<script setup lang="ts">
import {
  computed,
  ref,
  shallowRef,
  watch,
  onMounted,
  onBeforeUnmount,
  onActivated,
  onDeactivated,
} from "vue";
import { useFarmStore } from "../stores/farm";
import type { FarmWorld, SceneField } from "./farmWorld";
import type { PlantingPreview } from "../api/runs";
import "./sunnyFarm.css";
const farm = useFarmStore();
const props = defineProps<{ recommendation?: PlantingPreview }>();
defineEmits<{
  (e: "analyze"): void;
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
const fromAgent = computed(
  () =>
    !!props.recommendation &&
    props.recommendation.cropName === preview.value &&
    (props.recommendation.plotId ?? -1) === previewKey.value,
);
const pages = computed(() => Math.max(1, Math.ceil(farm.plots.length / 5)));
const plots = computed(() =>
  farm.plots.slice(page.value * 5, page.value * 5 + 5),
);
const fields = computed<SceneField[]>(() => [
  ...plots.value.map((p) => ({
    key: p.plotId,
    name: p.plotCode,
    crop: farm.cropName(p.cropId),
    fallow: p.plotStatus !== 1,
    warning: farm.pending.some((w) => w.plotId === p.plotId),
  })),
  {
    key: -1,
    name: "下一季的可能",
    crop: "",
    fallow: true,
    warning: false,
    virtual: true,
  },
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
async function init() {
  const version = ++initVersion;
  world.value?.dispose();
  world.value = undefined;
  error.value = "";
  loading.value = true;
  try {
    const { createFarmWorld } = await import("./farmWorld");
    if (disposed || version !== initVersion || !stage.value) return;
    world.value = createFarmWorld(stage.value, choose, () => {
      error.value = "三维场景暂时不可用，可以继续通过地块列表查看与分析。";
    });
    world.value.fields(fields.value);
    world.value.select(selectedKey.value);
    if (preview.value) world.value.preview(preview.value, previewKey.value);
    world.value.active(activated && !flat.value);
    world.value.motion(motion.value);
  } catch {
    error.value = "当前设备未能加载三维场景，可以使用平面列表查看地块。";
  } finally {
    if (version === initVersion) loading.value = false;
  }
}
function choose(key: number) {
  vacant.value = key === -1;
  if (key !== -1) void farm.select(key);
  world.value?.select(key, true);
}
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
    if (value.plotId != null) {
      await farm.select(value.plotId);
      if (props.recommendation !== value) return;
    }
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
  if (e.key === "Escape") expanded.value = false;
}
watch(
  () => farm.selectedId,
  (id) => {
    vacant.value = false;
    const i = farm.plots.findIndex((p) => p.plotId === id);
    if (i >= 0) page.value = Math.floor(i / 5);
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
watch(flat, (value) => world.value?.active(activated && !value));
watch(motion, (value) => world.value?.motion(value));
onMounted(() => {
  void init();
  document.addEventListener("keydown", escape);
});
onActivated(() => {
  activated = true;
  world.value?.active(!flat.value);
});
onDeactivated(() => {
  activated = false;
  world.value?.active(false);
});
onBeforeUnmount(() => {
  disposed = true;
  ++initVersion;
  world.value?.dispose();
  document.removeEventListener("keydown", escape);
});
</script>
<template>
  <div ref="root" class="sunny-farm" :class="{ expanded, 'flat-mode': flat }">
    <div class="farm-toolbar">
      <span class="world-badge"
        ><i></i> FIELD EXPLORER <b>{{ flat ? "地块列表" : "3D" }}</b></span
      >
      <div class="farm-toolbar-actions">
        <button :aria-pressed="motion" @click="motion = !motion">
          {{ motion ? "暂停动效" : "开启动效" }}</button
        ><button :aria-pressed="expanded" @click="toggleExpanded">
          {{ expanded ? "收起大视野 ↙" : "展开大视野 ↗" }}
        </button>
      </div>
    </div>
    <div v-if="!flat" class="scene-intro">
      <span class="scene-kicker">A SUNNY DAY ON YOUR FARM</span>
      <h3>把生长，看得更近。</h3>
      <p>田埂之间，每一季都有新的可能。</p>
    </div>
    <div class="farm-viewport" :class="{ hidden: flat }">
      <div class="scene-sun" aria-hidden="true"></div>
      <div ref="stage" class="three-stage" :aria-busy="loading"></div>
      <div v-if="loading" class="scene-fallback" role="status">
        正在展开你的农场…
      </div>
      <div v-if="error" class="scene-fallback" role="status">
        <p>{{ error }}</p>
        <button @click="flat = true">查看平面列表</button
        ><button @click="init">重试 3D</button>
      </div>
    </div>
    <div v-if="!flat" class="scene-footer">
      <div class="scene-map-note">
        示意农场布局 · 非实际地理边界<br />{{
          farm.demo ? "示例空间 / 演示数据" : "地块状态来自当前账号"
        }}
      </div>
      <div class="scene-navigation">
        <button aria-label="缩小农场" @click="world?.zoom(1.16)">−</button
        ><button aria-label="放大农场" @click="world?.zoom(0.86)">＋</button
        ><span></span><button @click="world?.overhead()">俯视</button
        ><button @click="world?.overview()">返回全景</button>
      </div>
      <span class="scene-hint">拖动旋转 · 滚轮缩放 · 右键平移 · 点击靠近</span>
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
          >你的田间漫游
          <small>{{ farm.plots.length }} 块地 + 1 块示意预留地</small></span
        ><button :aria-pressed="flat" @click="flat = !flat">
          {{ flat ? "返回 3D 场景" : "平面列表" }}
        </button>
      </div>
      <div class="field-chips" :class="{ 'as-grid': flat }">
        <button
          v-for="(p, i) in plots"
          :key="p.plotId"
          class="field-chip"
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
              >{{ String(page * 5 + i + 1).padStart(2, "0") }} /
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
    <div v-if="vacant && !recommendation" class="scene-selection vacant-selection">
      <div>
        <span class="selection-eyebrow">PLAN SOMETHING NEW</span>
        <h3>给下一季，留一点想象。</h3>
        <p>
          示意预留地尚未绑定真实地块。选择作物可查看外观，适种条件请交给助手进一步核实。
        </p>
        <div class="preview-crops" aria-label="空地种植预览">
          <button
            v-for="crop in ['番茄', '小麦', '玉米']"
            :key="crop"
            :aria-pressed="preview === crop"
            @click="updatePreview(crop)"
          >
            {{ crop }}</button
          ><button v-if="preview" @click="updatePreview('')">清空预览</button>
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
      <div>
        <span class="selection-eyebrow"
          >FIELD IN FOCUS /
          {{ farm.selected.plotStatus === 1 ? "种植中" : "休耕中" }}</span
        >
        <h3>{{ farm.selected.plotCode }}</h3>
        <p>
          {{ farm.selected.plotArea }} 亩 <span>·</span>
          {{ farm.selected.soilType || "土壤信息待补充" }} <span>·</span>
          <em :class="{ attention: warningCount }">{{
            warningCount ? `${warningCount} 条待关注预警` : "暂无未处理预警"
          }}</em>
        </p>
      </div>
      <button
        v-if="farm.selected.plotStatus !== 1"
        class="farm-action"
        @click="$emit('recommend', false)"
      >
        推荐种植作物 ↗</button
      ><button v-else class="farm-action" @click="$emit('analyze')">
        让 Agent 分析 ↗
      </button>
    </div>
  </div>
</template>
