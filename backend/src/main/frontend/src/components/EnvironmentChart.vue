<script setup lang="ts">
import { computed, getCurrentInstance, ref, watch } from "vue";
import type { Reading } from "../stores/farm";
const props = defineProps<{ readings: Reading[] }>();
const gradientId = `environment-fill-${getCurrentInstance()!.uid}`;
const metric = ref<"temperature" | "humidity">("temperature");
const color = computed(() =>
  metric.value === "temperature" ? "#cf8057" : "#4c9fb2",
);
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
  cursor.value = Math.max(
    0,
    Math.min(
      values.value.length - 1,
      Math.round(
        ((((e.clientX - rect.left) / rect.width) * 660 - 42) / 590) *
          (values.value.length - 1),
      ),
    ),
  );
}
const values = computed(() =>
  samples.value.map((r) => Number(r[metric.value])),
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
    samples.value[0]?.simTime,
    samples.value[Math.floor(samples.value.length / 2)]?.simTime,
    samples.value[samples.value.length - 1]?.simTime,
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
    @pointermove="inspect"
    @pointerleave="cursor = null"
    role="img"
    :aria-label="`${metric === 'temperature' ? '温度' : '空气湿度'}趋势，${values.length}条记录`"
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
        }}{{ metric === "temperature" ? "°" : "%" }}
      </text>
    </g>
    <polygon
      :points="`42,151 ${points} 632,151`"
      :fill="`url(#${gradientId})`"
    />
    <polyline
      :key="metric + points"
      class="animated-trend"
      pathLength="1"
      :points="points"
      fill="none"
      :stroke="color"
      stroke-width="2.5"
      stroke-linejoin="round"
      stroke-linecap="round"
    />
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
      >{{ cursor === null ? "最新记录" : "查看记录" }} ·
      {{ samples[activeIndex]?.simTime?.replace("T", " ") }}</span
    >
    <strong :style="{ color }"
      >{{ values[activeIndex]?.toFixed(1) }}
      {{ metric === "temperature" ? "℃" : "%" }}</strong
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
    <small>滑动查看历史 · 动画仅为展示，不代表实时采集</small>
  </div>
  <div v-else class="quiet-empty">暂无环境记录</div>
</template>
<style scoped>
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
