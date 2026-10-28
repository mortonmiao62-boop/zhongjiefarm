<script setup lang="ts">
import { computed } from "vue";
import { useFarmStore } from "../stores/farm";
import EnvironmentChart from "./EnvironmentChart.vue";
import {
  weatherSource,
  metricSource,
  weatherMetadata,
  observationAge,
} from "../utils/environment";
const farm = useFarmStore();
defineProps<{ compact?: boolean }>();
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
      {{ farm.demo ? "演示样本，非实时采集" : weatherSource(reading) }}
    </p>
    <details v-if="weatherMetadata(reading).reason">
      <summary>来源说明</summary>
      <p>
        {{ weatherMetadata(reading).reason }}
      </p>
    </details>
    <p v-if="weatherMetadata(reading).location">
      返回地区：{{ weatherMetadata(reading).location }} · 区域参考
    </p>
    <p v-if="observationAge(reading, farm.freshnessNow)" role="status">
      {{ observationAge(reading, farm.freshnessNow) }}
    </p>
    <p v-if="farm.readingError" role="status">
      {{ farm.readingError }}
      <button @click="farm.select(farm.selectedId!)">重试</button>
    </p>
    <dl>
      <div>
        <dt>温度</dt>
        <dd>{{ readingValue(reading?.temperature, "°C") }}</dd>
        <small>{{ metricSource(reading, "temperature") }}</small>
      </div>
      <div>
        <dt>空气湿度</dt>
        <dd>{{ readingValue(reading?.humidity, "%") }}</dd>
        <small>{{ metricSource(reading, "humidity") }}</small>
      </div>
      <div>
        <dt>光照</dt>
        <dd>{{ readingValue(reading?.lightVal, " lx") }}</dd>
        <small>{{ metricSource(reading, "lightVal") }}</small>
      </div>
      <div>
        <dt>降雨</dt>
        <dd>{{ readingValue(reading?.rainfall, " mm") }}</dd>
        <small>{{ metricSource(reading, "rainfall") }}</small>
      </div>
    </dl>
    <small
      >记录时间：{{ reading?.simTime?.replace("T", " ") || "暂无记录" }}</small
    >
  </section>
  <div v-if="!compact && farm.readings.length" class="field-history-chart">
    <EnvironmentChart :readings="farm.readings" />
  </div>
</template>
