<script setup lang="ts">
import {
  ref,
  shallowRef,
  watch,
  onMounted,
  onBeforeUnmount,
  onActivated,
  onDeactivated,
} from "vue";
import type { FarmWorld } from "./farmWorld";
import PageSkeleton from "./PageSkeleton.vue";
const props = defineProps<{
  cropId: number;
  cropName: string;
  plotName: string;
}>();
const stage = ref<HTMLElement>(),
  world = shallowRef<FarmWorld>(),
  loading = ref(true),
  failed = ref(false);
let disposed = false,
  active = true;
let lastPlot = "",
  lastCrop = "";
function update() {
  if (!world.value) return;
  if (lastPlot !== props.plotName) {
    world.value.fields([
      {
        key: -1,
        name: props.plotName,
        crop: props.cropName,
        fallow: true,
        virtual: true,
        warning: false,
        badge: "外观预览",
        position: { x: 0, z: 0 },
      },
    ]);
    lastPlot = props.plotName;
  }
  if (lastCrop === props.cropName) return;
  world.value.preview(props.cropName, -1);
  world.value.select(-1, !lastCrop);
  lastCrop = props.cropName;
}
async function init() {
  loading.value = true;
  failed.value = false;
  try {
    const { createFarmWorld } = await import("./farmWorld");
    if (disposed || !stage.value) return;
    world.value?.dispose();
    world.value = createFarmWorld(
      stage.value,
      () => {},
      () => (failed.value = true),
    );
    lastPlot = "";
    lastCrop = "";
    stage.value
      .querySelector("canvas")
      ?.setAttribute(
        "aria-label",
        "候选作物三维外观：拖动旋转，Ctrl 加滚轮缩放",
      );
    world.value.motion(!matchMedia("(prefers-reduced-motion:reduce)").matches);
    update();
    world.value.active(active);
  } catch {
    failed.value = true;
  } finally {
    loading.value = false;
  }
}
watch(() => [props.cropId, props.cropName, props.plotName], update);
onMounted(init);
onActivated(() => {
  active = true;
  world.value?.active(true);
});
onDeactivated(() => {
  active = false;
  world.value?.active(false);
});
onBeforeUnmount(() => {
  disposed = true;
  world.value?.dispose();
});
</script>
<template>
  <section class="planting-scene" aria-label="候选作物外观预览">
    <header>
      <span>{{ cropName }} · 3D 外观</span><small>示意预览，非实际种植</small>
    </header>
    <div class="planting-scene-stage" ref="stage"></div>
    <div v-if="loading" class="planting-scene-state">
      <PageSkeleton kind="scene" />
    </div>
    <div v-if="failed" class="planting-scene-state">
      <p>{{ cropName }} · 三维视图暂不可用，仍可比较与保存候选</p>
      <button @click="init">重试模型</button>
    </div>
    <footer v-if="!failed">
      <span>拖动旋转 · Ctrl + 滚轮缩放</span>
      <div>
        <button aria-label="缩小预览" @click="world?.zoom(1.15)">−</button
        ><button aria-label="放大预览" @click="world?.zoom(0.87)">＋</button
        ><button @click="world?.overview()">全景</button>
      </div>
    </footer>
  </section>
</template>
