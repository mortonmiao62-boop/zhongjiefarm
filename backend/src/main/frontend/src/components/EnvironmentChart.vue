<script setup lang="ts">
import { computed, ref } from "vue";
import type { Reading } from "../stores/farm";
const props = defineProps<{ readings: Reading[] }>();
const metric = ref<"temperature" | "humidity">("temperature");
const values = computed(() =>
  props.readings.map((r) => Number(r[metric.value])).filter(Number.isFinite),
);
const low = computed(
  () =>
    Math.floor(
      Math.min(...values.value, metric.value === "temperature" ? 10 : 20) / 10,
    ) * 10,
);
const high = computed(
  () =>
    Math.ceil(
      Math.max(...values.value, metric.value === "temperature" ? 30 : 80) / 10,
    ) * 10,
);
const points = computed(() =>
  values.value
    .map(
      (value, i) =>
        `${42 + (i / Math.max(1, values.value.length - 1)) * 590},${151 - ((value - low.value) / (high.value - low.value || 1)) * 117}`,
    )
    .join(" "),
);
const times = computed(() =>
  [
    props.readings[0]?.simTime,
    props.readings[Math.floor(props.readings.length / 2)]?.simTime,
    props.readings[props.readings.length - 1]?.simTime,
  ].map((t) =>
    t
      ? new Date(t).toLocaleTimeString("zh-CN", {
          hour: "2-digit",
          minute: "2-digit",
        })
      : "",
  ),
);
</script>
<template>
  <div class="chart-head">
    <div>
      <span class="eyebrow">ENVIRONMENT</span>
      <h3>环境的变化</h3>
    </div>
    <div class="segmented" aria-label="图表指标">
      <button
        :class="{ active: metric === 'temperature' }"
        :aria-pressed="metric === 'temperature'"
        @click="metric = 'temperature'"
      >
        温度</button
      ><button
        :class="{ active: metric === 'humidity' }"
        :aria-pressed="metric === 'humidity'"
        @click="metric = 'humidity'"
      >
        空气湿度
      </button>
    </div>
  </div>
  <svg
    v-if="values.length"
    viewBox="0 0 660 195"
    class="env-chart"
    role="img"
    :aria-label="`${metric === 'temperature' ? '温度' : '空气湿度'}趋势，${values.length}条记录`"
  >
    <defs>
      <linearGradient id="chart-fill" x1="0" y1="0" x2="0" y2="1">
        <stop offset="0" stop-color="#8eaa7d" stop-opacity=".23" />
        <stop offset="1" stop-color="#8eaa7d" stop-opacity="0" />
      </linearGradient>
    </defs>
    <g v-for="n in 4" :key="n">
      <line
        x1="42"
        x2="634"
        :y1="34 + (n - 1) * 39"
        :y2="34 + (n - 1) * 39"
        stroke="#e7e8df"
        stroke-dasharray="3 5"
      />
      <text x="3" :y="38 + (n - 1) * 39" fill="#858b80" font-size="11">
        {{ Math.round(high - ((n - 1) * (high - low)) / 3)
        }}{{ metric === "temperature" ? "°" : "%" }}
      </text>
    </g>
    <polygon :points="`42,151 ${points} 632,151`" fill="url(#chart-fill)" />
    <polyline
      :points="points"
      fill="none"
      stroke="#5b7859"
      stroke-width="2.5"
      stroke-linejoin="round"
      stroke-linecap="round"
    />
    <text
      v-for="(time, i) in times"
      :key="i"
      :x="42 + i * 295"
      y="183"
      :text-anchor="i === 2 ? 'end' : i === 1 ? 'middle' : 'start'"
      fill="#858b80"
      font-size="11"
    >
      {{ time }}
    </text>
  </svg>
  <div v-else class="quiet-empty">暂无环境记录</div>
</template>
