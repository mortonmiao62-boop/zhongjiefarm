<script setup lang="ts">
import { computed, getCurrentInstance, ref, watch } from "vue";
import type { Reading } from "../stores/farm";
import { metricSource } from "../utils/environment";
import { formatDate } from "../utils/date";
const props = defineProps<{ readings: Reading[] }>();
const gradientId = `environment-fill-${getCurrentInstance()!.uid}`;
const metrics = {
  temperature: { label: "温度", unit: "℃", color: "#cf8057" },
  humidity: { label: "空气湿度", unit: "%", color: "#4c9fb2" },
  lightVal: { label: "光照", unit: "lx", color: "#b99b45" },
  rainfall: { label: "降雨", unit: "mm", color: "#738abe" },
};
const metric = ref<keyof typeof metrics>("temperature");
const color = computed(() => metrics[metric.value].color);
watch(metric, () => (cursor.value = null));
const samples = computed(() =>
  props.readings.filter(
    (r) => r[metric.value] != null && Number.isFinite(Number(r[metric.value])),
  ),
);
const cursor = ref<number | null>(null);
watch(
  () => props.readings,
  () => {
    cursor.value = null;
  },
);
const activeIndex = computed(() =>
  Math.min(
    cursor.value ?? Math.max(0, values.value.length - 1),
    values.value.length - 1,
  ),
);
const activePoint = computed(() =>
  points.value.split(" ")[activeIndex.value]?.split(",").map(Number),
);
function inspect(e: PointerEvent) {
  const rect = (e.currentTarget as SVGElement).getBoundingClientRect();
  const x = ((e.clientX - rect.left) / rect.width) * 660;
  const coordinates = points.value
    .split(" ")
    .map((point) => Number(point.split(",")[0]));
  cursor.value = coordinates.reduce(
    (best, value, index) =>
      Math.abs(value - x) < Math.abs(coordinates[best] - x) ? index : best,
    0,
  );
}
const values = computed(() =>
  samples.value.map((r) => Number(r[metric.value])),
);
const low = computed(() =>
  metric.value === "rainfall"
    ? 0
    : Math.floor(
        Math.min(...values.value, metric.value === "temperature" ? 10 : 20) /
          10,
      ) * 10,
);
const high = computed(
  () =>
    Math.ceil(
      Math.max(
        ...values.value,
        metric.value === "rainfall"
          ? 1
          : metric.value === "temperature"
            ? 30
            : 80,
      ) / 10,
    ) * 10,
);
const points = computed(() =>
  values.value
    .map(
      (value, i) =>
        `${42 + (props.readings.indexOf(samples.value[i]) / Math.max(1, props.readings.length - 1)) * 590},${151 - ((value - low.value) / (high.value - low.value || 1)) * 117}`,
    )
    .join(" "),
);
const segments = computed(() => {
  const result: string[] = [];
  let group: string[] = [],
    previous: Reading | undefined;
  props.readings.forEach((row) => {
    const index = samples.value.indexOf(row),
      point = points.value.split(" ")[index];
    if (index < 0) {
      if (group.length) result.push(group.join(" "));
      group = [];
      previous = undefined;
      return;
    }
    if (
      previous &&
      (metricSource(previous, metric.value) !==
        metricSource(row, metric.value) ||
        new Date(row.simTime).getTime() - new Date(previous.simTime).getTime() >
          14400000)
    ) {
      if (group.length) result.push(group.join(" "));
      group = [];
    }
    group.push(point);
    previous = row;
  });
  if (group.length) result.push(group.join(" "));
  return result;
});
const times = computed(() =>
  [
    samples.value[0]?.simTime,
    samples.value[Math.floor(samples.value.length / 2)]?.simTime,
    samples.value[samples.value.length - 1]?.simTime,
  ].map((t) =>
    t
      ? new Date(t).toLocaleTimeString("zh-CN", {
          hour: "2-digit",
          timeZone: "Asia/Shanghai",
          minute: "2-digit",
        })
      : "",
  ),
);
</script>
<template>
  <div class="chart-head">
    <div>
      <span class="eyebrow">环境趋势</span>
      <h3>环境的变化</h3>
    </div>
    <div class="segmented" aria-label="图表指标">
      <button
        v-for="(item, key) in metrics"
        :key="key"
        :class="{ active: metric === key }"
        :aria-pressed="metric === key"
        @click="metric = key"
      >
        {{ item.label }}
      </button>
    </div>
  </div>
  <svg
    v-if="values.length"
    viewBox="0 0 660 195"
    class="env-chart"
    @pointermove="inspect"
    @pointerleave="cursor = null"
    role="img"
    :aria-label="`${metrics[metric].label}${metric === 'rainfall' ? '柱状图' : '趋势'}，${values.length}条记录`"
  >
    <defs>
      <linearGradient :id="gradientId" x1="0" y1="0" x2="0" y2="1">
        <stop offset="0" :stop-color="color" stop-opacity=".23" />
        <stop offset="1" :stop-color="color" stop-opacity="0" />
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
        }}{{ metrics[metric].unit }}
      </text>
    </g>
    <g v-if="metric === 'rainfall'">
      <rect
        v-for="(point, index) in points.split(' ')"
        :key="index"
        class="rain-bar"
        :x="
          Number(point.split(',')[0]) -
          Math.min(12, 220 / Math.max(1, readings.length))
        "
        :y="Number(point.split(',')[1])"
        :width="Math.min(24, 440 / Math.max(1, readings.length))"
        :height="151 - Number(point.split(',')[1])"
        rx="3"
        :fill="color"
      />
    </g>
    <template v-else>
      <polyline
        v-for="(segment, index) in segments"
        :key="metric + segment + index"
        class="animated-trend"
        pathLength="1"
        :points="segment"
        fill="none"
        :stroke="color"
        stroke-width="2.5"
        stroke-linejoin="round"
        stroke-linecap="round"
      />
      <circle
        v-for="(point, index) in points.split(' ')"
        :key="index"
        :cx="Number(point.split(',')[0])"
        :cy="Number(point.split(',')[1])"
        r="2.5"
        :fill="color"
      />
    </template>
    <g v-if="activePoint">
      <line
        :x1="activePoint[0]"
        :x2="activePoint[0]"
        y1="32"
        y2="151"
        stroke="#849e78"
        stroke-dasharray="3 4"
      />
      <circle
        class="reading-halo"
        :cx="activePoint[0]"
        :cy="activePoint[1]"
        r="8"
        :fill="color + '40'"
      />
      <circle
        :cx="activePoint[0]"
        :cy="activePoint[1]"
        r="4"
        :fill="color"
        stroke="white"
        stroke-width="2"
      />
    </g>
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
  <div v-if="values.length" class="chart-inspector">
    <span
      >{{ cursor === null ? "最近有值记录" : "查看记录" }} ·
      {{ formatDate(samples[activeIndex]?.simTime) }}</span
    >
    <strong :style="{ color }"
      >{{ values[activeIndex]?.toFixed(1) }} {{ metrics[metric].unit }}</strong
    >
    <input
      aria-label="浏览环境历史记录"
      type="range"
      :style="{ accentColor: color }"
      min="0"
      :max="values.length - 1"
      :value="activeIndex"
      @input="cursor = Number(($event.target as HTMLInputElement).value)"
    />
    <small
      >{{ metricSource(samples[activeIndex], metric) }} · 滑动查看 ·
      缺失记录不补值</small
    >
  </div>
  <div v-else class="quiet-empty">暂无该指标记录</div>
</template>
<style scoped>
.rain-bar {
  opacity: 0.8;
}
.animated-trend {
  stroke-dasharray: 1;
  stroke-dashoffset: 0;
  animation: draw-trend 1.2s ease-out;
}
.reading-halo {
  animation: reading-pulse 2.5s ease-in-out infinite;
  transform-box: fill-box;
  transform-origin: center;
}
.chart-inspector {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  font-size: 11px;
  color: #75846a;
  margin: 0 10px 12px;
}
.chart-inspector strong {
  margin-left: auto;
  color: #42623e;
}
.chart-inspector input {
  width: 100%;
  accent-color: #5b7859;
}
.chart-inspector small {
  font-size: 10px;
}
@keyframes draw-trend {
  from {
    stroke-dashoffset: 1;
  }
  to {
    stroke-dashoffset: 0;
  }
}
@keyframes reading-pulse {
  50% {
    transform: scale(1.5);
    opacity: 0.4;
  }
}
@media (prefers-reduced-motion: reduce) {
  .animated-trend,
  .reading-halo {
    animation: none;
  }
}
</style>
