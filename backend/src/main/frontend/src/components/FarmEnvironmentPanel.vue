<script setup lang="ts">
import { computed } from "vue";
import { useFarmStore } from "../stores/farm";
import EnvironmentChart from "./EnvironmentChart.vue";
const farm = useFarmStore();
const reading = computed(() => farm.latest);
function readingValue(value: unknown, unit: string) {
  return value != null && Number.isFinite(Number(value))
    ? Number(value).toLocaleString() + unit
    : "尚未采集";
}
</script>
<template>
  <section class="field-environment">
    <h4>环境记录</h4>
    <p class="reading-source">
      {{
        farm.demo ? "演示样本，非实时采集" : "环境记录接口 · 可能包含模拟数据"
      }}
    </p>
    <p v-if="farm.readingError" role="status">
      {{ farm.readingError }}
      <button @click="farm.select(farm.selectedId!)">重试</button>
    </p>
    <dl>
      <div>
        <dt>温度</dt>
        <dd>{{ readingValue(reading?.temperature, "°C") }}</dd>
      </div>
      <div>
        <dt>空气湿度</dt>
        <dd>{{ readingValue(reading?.humidity, "%") }}</dd>
      </div>
      <div>
        <dt>光照</dt>
        <dd>{{ readingValue(reading?.lightVal, " lx") }}</dd>
      </div>
      <div>
        <dt>降雨</dt>
        <dd>{{ readingValue(reading?.rainfall, " mm") }}</dd>
      </div>
    </dl>
    <small
      >记录时间：{{ reading?.simTime?.replace("T", " ") || "暂无记录" }}</small
    >
  </section>
  <div v-if="farm.readings.length" class="field-history-chart">
    <EnvironmentChart :readings="farm.readings" />
  </div>
</template>
