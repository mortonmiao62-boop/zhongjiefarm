<script setup lang="ts">
import { computed } from "vue";
import { useFarmStore } from "../stores/farm";
const props = defineProps<{
  layer: "crop" | "environment" | "warning" | "planning";
  virtualOnly?: boolean;
}>();
const emit = defineEmits<{ (e: "choose", key: number): void }>();
const farm = useFarmStore();
const cropDistribution = computed(() => {
  const groups = new Map<
    string,
    { name: string; count: number; area: number }
  >();
  for (const plot of farm.plots) {
    const name = plot.plotStatus === 1 ? farm.cropName(plot.cropId) : "休耕地";
    const group = groups.get(name) || { name, count: 0, area: 0 };
    group.count++;
    group.area += Number(plot.plotArea) || 0;
    groups.set(name, group);
  }
  return [...groups.values()];
});

const warningPlots = computed(() =>
  farm.plots.filter((p) => farm.pending.some((w) => w.plotId === p.plotId)),
);
const planningPlots = computed(() =>
  props.virtualOnly
    ? []
    : farm.plots.filter((p) => p.plotStatus !== 1).slice(0, 1),
);
</script>
<template>
  <section class="layer-summary" :data-view="props.layer">
    <template v-if="props.layer === 'crop'">
      <h4>全场作物分布</h4>
      <div class="crop-distribution">
        <span v-for="item in cropDistribution" :key="item.name"
          ><b>{{ item.name }}</b
          >{{ item.count }} 块 · {{ item.area.toFixed(1) }} 亩</span
        >
      </div>
      <p v-if="!farm.plots.length">暂无登记地块。</p>
    </template>
    <template v-else-if="props.layer === 'environment'">
      <h4>当前地块环境</h4>
      <p>选择田块查看采样时间、环境指标与历史趋势。空地没有环境记录。</p>
    </template>
    <template v-else-if="props.layer === 'warning'">
      <p>
        {{
          farm.demo
            ? "演示提示，不代表真实风险"
            : "区域气象阈值参考，不等于田间灾害判定"
        }}
      </p>
      <p v-if="farm.unverifiedWarnings.length">
        {{
          farm.unverifiedWarnings.length
        }}条历史或来源未核实的提示已保留，不计入当前实时提醒。
      </p>
      <h4>
        {{ farm.pending.length }} 条待关注 · {{ warningPlots.length }} 块地
      </h4>
      <button
        v-for="plot in warningPlots"
        :key="plot.plotId"
        class="layer-plot-link"
        @click="emit('choose', plot.plotId)"
      >
        {{ plot.plotCode }} <span>查看预警 →</span>
      </button>
      <p v-if="!warningPlots.length">
        {{ farm.error ? "部分预警信息尚未加载成功。" : "当前没有待处理预警。" }}
      </p>
    </template>
    <template v-else>
      <h4>选择规划空间</h4>
      <button
        v-for="plot in planningPlots"
        :key="plot.plotId"
        class="layer-plot-link"
        @click="emit('choose', plot.plotId)"
      >
        {{ plot.plotCode }} <span>休耕地 →</span>
      </button>
      <button
        v-if="!planningPlots.length"
        class="layer-plot-link"
        @click="emit('choose', -1)"
      >
        示意预留空地 <span>外观试种 →</span>
      </button>
      <p>推荐、比较与保存由农事助手完成，预览不会执行种植。</p>
    </template>
  </section>
</template>
