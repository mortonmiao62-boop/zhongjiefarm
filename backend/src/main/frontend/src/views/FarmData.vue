<script setup lang="ts">
import { computed, ref, watch } from "vue";
import { useFarmStore } from "../stores/farm";
import {
  weatherSource,
  metricSource,
  observationAge,
} from "../utils/environment";
import EnvironmentChart from "../components/EnvironmentChart.vue";
import Icon from "../components/Icon.vue";
const farm = useFarmStore();
const count = ref(12);
const metrics = [
  {
    key: "temperature",
    label: "温度",
    unit: "℃",
    color: "#c37a54",
    icon: "temp",
  },
  {
    key: "humidity",
    label: "空气湿度",
    unit: "%",
    color: "#4d95a0",
    icon: "drop",
  },
  { key: "lightVal", label: "光照", unit: "lx", color: "#b39943", icon: "sun" },
  {
    key: "rainfall",
    label: "降雨",
    unit: "mm",
    color: "#7a88b1",
    icon: "drop",
  },
] as const;
type MetricKey = (typeof metrics)[number]["key"];
function values(key: MetricKey) {
  return farm.readings
    .map((r) => r[key])
    .filter((v): v is number => v != null && Number.isFinite(Number(v)))
    .map(Number);
}
function extent(key: MetricKey) {
  const v = values(key);
  return v.length ? [Math.min(...v), Math.max(...v)] : null;
}
function spark(key: MetricKey) {
  const bounds = extent(key);
  if (!bounds) return "";
  let continuous = false,
    path = "";
  farm.readings.forEach((r, i) => {
    const v = r[key],
      previous = farm.readings[i - 1];
    if (v == null || !Number.isFinite(Number(v))) {
      continuous = false;
      return;
    }
    const connected =
      continuous &&
      previous &&
      metricSource(previous, key) === metricSource(r, key) &&
      new Date(r.simTime).getTime() - new Date(previous.simTime).getTime() <=
        14400000;
    path += `${connected ? "L" : "M"}${((i / Math.max(1, farm.readings.length - 1)) * 180).toFixed(1)},${(38 - ((Number(v) - bounds[0]) / (bounds[1] - bounds[0] || 1)) * 28).toFixed(1)} `;
    continuous = true;
  });
  return path;
}
const history = computed(() =>
  [...farm.readings].sort(
    (a, b) => new Date(b.simTime).getTime() - new Date(a.simTime).getTime(),
  ),
);
watch(
  () => farm.selectedId,
  () => (count.value = 12),
);
function metric(value: number | null | undefined) {
  return value == null ? "—" : value;
}
</script>
<template>
  <section class="farm-data page-enter">
    <header>
      <h1>农田数据</h1>
      <select
        v-if="farm.plots.length"
        :value="farm.selectedId"
        aria-label="选择地块"
        @change="
          farm.select(Number(($event.target as HTMLSelectElement).value))
        "
      >
        <option
          v-for="plot in farm.plots"
          :key="plot.plotId"
          :value="plot.plotId"
        >
          {{ plot.plotCode }}
        </option>
      </select>
    </header>
    <div v-if="farm.error" class="error-banner" role="alert">
      {{ farm.error }} <button @click="farm.load">重试</button>
    </div>
    <template v-if="farm.selected">
      <div class="data-field-heading">
        <span
          >{{ farm.selected.plotCode }} ·
          {{ farm.cropName(farm.selected.cropId) }}</span
        ><small>{{
          observationAge(farm.latest, farm.freshnessNow) || "暂无观测时间"
        }}</small>
      </div>
      <p v-if="farm.readingError" class="error-banner">
        {{ farm.readingError }}
        <button @click="farm.select(farm.selectedId!)">重试</button>
      </p>
      <div class="data-metrics">
        <article
          v-for="item in metrics"
          :key="item.key"
          :style="{ '--metric-color': item.color }"
        >
          <header>
            <span>{{ item.label }}</span
            ><Icon :name="item.icon" :size="18" />
          </header>
          <strong
            >{{ metric(farm.latest?.[item.key])
            }}<small>{{ item.unit }}</small></strong
          >
          <svg viewBox="0 0 180 48" aria-hidden="true">
            <path
              :d="spark(item.key)"
              fill="none"
              stroke="currentColor"
              stroke-width="2"
              stroke-linecap="round"
            />
          </svg>
          <small>{{ metricSource(farm.latest, item.key) }}</small>
        </article>
      </div>
      <div class="data-visual-grid">
        <section class="data-trends">
          <EnvironmentChart :readings="farm.readings" />
        </section>
        <aside class="data-range">
          <span class="eyebrow">近24小时记录</span>
          <h2>环境摘要</h2>
          <dl>
            <div v-for="item in metrics" :key="item.key">
              <dt>{{ item.label }}范围</dt>
              <dd>
                {{ extent(item.key)?.join(" — ") ?? "暂无记录" }}
                <small v-if="extent(item.key)">{{ item.unit }}</small>
              </dd>
            </div>
          </dl>
          <p>{{ weatherSource(farm.latest) }}</p>
          <small>区域天气不等于田间实测；空气湿度不能代替土壤水分。</small>
        </aside>
      </div>
      <section class="data-warnings">
        <h2>
          观测明细 <small>{{ history.length }} 条</small>
        </h2>
        <div class="history-table">
          <table>
            <thead>
              <tr>
                <th>时间</th>
                <th>气温 °C</th>
                <th>湿度 %</th>
                <th>光照 lx</th>
                <th>降雨 mm</th>
                <th>来源</th>
              </tr>
            </thead>
            <tbody>
              <tr
                v-for="(row, index) in history.slice(0, count)"
                :key="row.weatherId ?? index"
              >
                <td>
                  {{
                    new Date(row.simTime).toLocaleString("zh-CN", {
                      timeZone: "Asia/Shanghai",
                    })
                  }}
                </td>
                <td>{{ metric(row.temperature) }}</td>
                <td>{{ metric(row.humidity) }}</td>
                <td>{{ metric(row.lightVal) }}</td>
                <td>{{ metric(row.rainfall) }}</td>
                <td>{{ weatherSource(row) }}</td>
              </tr>
            </tbody>
          </table>
        </div>
        <p v-if="!history.length">暂无记录</p>
        <button
          v-if="count < history.length"
          class="text-link"
          @click="count += 12"
        >
          更多记录
        </button>
      </section>
      <section class="data-warnings">
        <h2>
          待关注
          <small>{{
            farm.pending.filter((w) => w.plotId === farm.selectedId).length
          }}</small>
        </h2>
        <p
          v-for="warning in farm.pending.filter(
            (w) => w.plotId === farm.selectedId,
          )"
          :key="warning.warnId"
        >
          {{ warning.warnKind }} · {{ warning.realVal }}
        </p>
        <p v-if="!farm.pending.some((w) => w.plotId === farm.selectedId)">
          暂无提醒
        </p>
        <details>
          <summary>数据说明</summary>
          <p>
            区域天气不等于田间实测；缺失值不代表零。历史来源未核实的提醒不计入当前提醒。
          </p>
        </details>
      </section></template
    >
    <div v-else class="data-empty">
      尚未登记田块 <router-link to="/fields">添加田块 ↗</router-link>
    </div>
  </section>
</template>
<style scoped>
.data-field-heading {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 18px;
  color: #53634f;
  font-size: 13px;
}
.data-field-heading small {
  color: #7c8575;
}
.data-metrics {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
}
.data-metrics article {
  padding: 20px;
  background: #fffef9;
  border: 1px solid #e8e4d9;
  border-radius: 16px;
  min-width: 0;
  color: var(--metric-color);
  box-shadow: 0 5px 20px #574b2610;
}
.data-metrics header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 13px;
  color: #65705d;
}
.data-metrics strong {
  display: block;
  font-size: 30px;
  letter-spacing: -1px;
  margin-top: 18px;
  font-weight: 600;
}
.data-metrics strong small {
  font-size: 12px;
  margin-left: 5px;
  letter-spacing: 0;
}
.data-metrics svg {
  display: block;
  width: 100%;
  height: 48px;
  margin-top: 6px;
}
.data-metrics article > small {
  font-size: 11px;
  color: #7f8878;
}
.data-visual-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 260px;
  gap: 22px;
  margin-top: 22px;
  align-items: start;
}
.data-trends {
  background: #fffef9;
  border: 1px solid #e8e4d9;
  border-radius: 18px;
  padding: 24px;
  min-width: 0;
}
.data-range {
  padding: 20px 8px;
}
.data-range h2 {
  font-size: 18px;
  margin: 10px 0 24px;
}
.data-range dl > div {
  padding: 12px 0;
  border-bottom: 1px solid #e5e1d6;
}
.data-range dt {
  font-size: 12px;
  color: #7f8878;
}
.data-range dd {
  margin: 6px 0 0;
  font-size: 15px;
  color: #4a5d44;
}
.data-range dd small {
  font-size: 11px;
}
.data-range p,
.data-range > small {
  font-size: 12px;
  line-height: 1.7;
  color: #7f8878;
}
@media (max-width: 900px) {
  .data-metrics {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .data-visual-grid {
    grid-template-columns: 1fr;
  }
  .data-range dl {
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: 0 20px;
  }
  .data-trends {
    padding: 16px;
  }
}
@media (max-width: 450px) {
  .data-metrics {
    gap: 10px;
  }
  .data-metrics article {
    padding: 14px;
  }
  .data-metrics strong {
    font-size: 25px;
  }
  .data-range dl {
    grid-template-columns: 1fr;
  }
}
.farm-data {
  max-width: 1120px;
  margin: auto;
}
.history-table {
  overflow-x: auto;
}
.history-table table {
  width: 100%;
  border-collapse: collapse;
  font-size: 12px;
  white-space: nowrap;
}
.history-table td,
.history-table th {
  padding: 12px 10px;
  text-align: left;
  border-bottom: 1px solid #e6ebdf;
}
.history-table th {
  color: #74836e;
  font-weight: 500;
}
.farm-data > header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 24px;
  gap: 16px;
}
.farm-data h1 {
  font-size: 26px;
  margin: 0;
}
.farm-data select {
  max-width: 55%;
  padding: 12px;
  border: 1px solid #dce4d7;
  border-radius: 10px;
  background: #fff;
}
.farm-data :deep(.field-environment) {
  background: #fffdf7;
  padding: 24px;
  border-radius: 18px;
}
.data-warnings,
.data-empty {
  margin-top: 20px;
  background: #fffdf7;
  border: 1px solid #e1e7da;
  padding: 24px;
  border-radius: 18px;
}
.data-warnings h2 {
  font-size: 18px;
}
.data-warnings p {
  font-size: 14px;
}
.data-warnings details {
  margin-top: 24px;
  color: #72816e;
  font-size: 12px;
}
</style>
