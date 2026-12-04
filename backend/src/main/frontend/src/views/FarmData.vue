<script setup lang="ts">
import {
  computed,
  ref,
  watch,
  onActivated,
  onDeactivated,
  onBeforeUnmount,
  nextTick,
} from "vue";
import { useRoute } from "vue-router";
import { useFarmStore } from "../stores/farm";
import {
  weatherSource,
  weatherMetadata,
  metricSource,
  observationAge,
} from "../utils/environment";
import EnvironmentChart from "../components/EnvironmentChart.vue";
import Icon from "../components/Icon.vue";
import { formatDate } from "../utils/date";
const farm = useFarmStore();
const route = useRoute();
const lastReading = computed(() =>
  farm.latest?.dataSource === "unavailable"
    ? [...farm.readings]
        .reverse()
        .find(
          (reading) =>
            reading.dataSource !== "unavailable" &&
            [
              reading.temperature,
              reading.humidity,
              reading.lightVal,
              reading.rainfall,
            ].some((value) => value != null),
        )
    : farm.latest,
);
const weatherFailure = computed(() =>
  farm.latest?.dataSource === "unavailable"
    ? weatherMetadata(farm.latest).reason || "天气同步未取得观测值"
    : "",
);
const warningScope = ref("all");
const warningFilter = ref("all");
async function showActiveWarnings() {
  warningScope.value = "all";
  warningFilter.value = "active";
  await nextTick();
  document
    .getElementById("field-warnings")
    ?.scrollIntoView({ block: "start", behavior: "smooth" });
}
const acknowledging = ref<number | null>(null),
  ackError = ref("");
async function acknowledge(id: number) {
  if (acknowledging.value != null) return;
  acknowledging.value = id;
  ackError.value = "";
  try {
    await farm.ackWarning(id);
  } catch (e) {
    ackError.value = (e as Error).message;
  } finally {
    acknowledging.value = null;
  }
}
const plotWarnings = computed(() =>
  farm.warnings
    .filter(
      (warning) =>
        warningScope.value === "all" || warning.plotId === farm.selectedId,
    )
    .sort((a, b) => b.warnId - a.warnId),
);
const currentWarnings = computed(() =>
  plotWarnings.value.filter((warning) => farm.pending.includes(warning)),
);
const historyLimit = ref(6);
const warningRows = computed(() =>
  plotWarnings.value.filter(
    (w) =>
      warningFilter.value === "all" ||
      (warningFilter.value === "processed"
        ? w.dealFlag === 3
        : warningFilter.value === "active"
          ? farm.pending.includes(w)
          : w.dealFlag !== 3 && !farm.pending.includes(w)),
  ),
);
watch([warningScope, warningFilter], () => {
  historyLimit.value = 6;
});
let warningTimer: ReturnType<typeof setInterval> | undefined;
onActivated(() => {
  void farm.refreshWarnings();
  clearInterval(warningTimer);
  warningTimer = setInterval(() => {
    if (!document.hidden) void farm.refreshWarnings();
  }, 30000);
});
watch(
  [
    () => route.path,
    () => route.query.warnings,
    () => route.query.plot,
    () => farm.plots,
  ],
  async ([path, show, plot]) => {
    if (path !== "/data" || show !== "1") return;
    const id = Number(plot);
    if (!farm.plots.some((field) => field.plotId === id)) return;
    warningScope.value = "selected";
    warningFilter.value = "all";
    if (farm.selectedId !== id) void farm.select(id);
    await nextTick();
    if (route.path === "/data")
      document
        .getElementById("field-warnings")
        ?.scrollIntoView({ block: "start" });
  },
  { immediate: true },
);
onDeactivated(() => clearInterval(warningTimer));
onBeforeUnmount(() => clearInterval(warningTimer));
watch(
  () => farm.selectedId,
  () => {
    historyLimit.value = 6;
  },
);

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
  farm.readings
    .filter((row) =>
      [row.temperature, row.humidity, row.lightVal, row.rainfall].some(
        (value) => value != null,
      ),
    )
    .sort(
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
      <p
        v-if="farm.readingError || weatherFailure"
        class="error-banner"
        role="status"
      >
        {{ farm.readingError || weatherFailure }}
        <button @click="farm.select(farm.selectedId!)">重试</button>
      </p>
      <button
        v-if="farm.pending.length"
        class="data-alert-summary"
        @click="showActiveWarnings"
      >
        <Icon name="alert" :size="20" /><span
          ><b>{{ farm.pending.length }} 条预警待关注</b
          ><small>查看对应田块和触发记录</small></span
        ><Icon name="arrow" :size="18" />
      </button>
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
            >{{ metric(lastReading?.[item.key])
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
          <small>{{ metricSource(lastReading, item.key) }}</small>
        </article>
      </div>
      <div class="data-visual-grid">
        <section class="data-trends">
          <EnvironmentChart :readings="farm.readings" />
        </section>
        <aside class="data-range">
          <span class="eyebrow">当前已载入记录</span>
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
          <p>{{ weatherSource(lastReading) }}</p>
          <small v-if="lastReading && lastReading !== farm.latest"
            >上次可用记录 · {{ formatDate(lastReading.simTime) }}</small
          >
          <small>区域天气不等于田间实测；空气湿度不能代替土壤水分。</small>
        </aside>
      </div>

      <section id="field-warnings" class="data-warnings warning-panel">
        <header class="warning-heading">
          <div>
            <h2>预警记录</h2>
            <small
              >天气参考提醒，未结合生育期与设施条件作病害诊断；不据此直接浇水或用药。</small
            >
            <p>
              {{
                warningScope === "all" ? "我的全部田块" : farm.selected.plotCode
              }}
              · {{ plotWarnings.length }} 条
            </p>
          </div>
          <span class="warning-count"
            >{{ currentWarnings.length }} 条待关注</span
          >
        </header>
        <div class="warning-controls">
          <select v-model="warningScope" aria-label="预警田块范围">
            <option value="all">全部田块</option>
            <option value="selected">当前田块</option></select
          ><select v-model="warningFilter" aria-label="预警处理状态">
            <option value="all">全部记录</option>
            <option value="active">待关注</option>
            <option value="processed">天气提醒已解除</option>
            <option value="unverified">历史与待核实</option></select
          ><button
            type="button"
            :disabled="farm.warningRefreshing"
            @click="farm.refreshWarnings()"
          >
            {{ farm.warningRefreshing ? "同步中…" : "刷新" }}
          </button>
        </div>
        <p v-if="farm.warningError" class="error" role="alert">
          {{ farm.warningError }}，保留上次记录。
        </p>
        <p v-if="ackError" class="error" role="alert">{{ ackError }}</p>
        <p v-if="!warningRows.length" class="warning-empty">当前范围暂无记录</p>
        <ul class="warning-list">
          <li
            v-for="warning in warningRows.slice(0, historyLimit)"
            :key="warning.warnId"
          >
            <div>
              <strong>{{ warning.warnKind }}</strong
              ><small
                >{{
                  farm.plots.find((p) => p.plotId === warning.plotId)?.plotCode
                }}<template v-if="warning.observedAt">
                  ·
                  {{ formatDate(warning.observedAt) }}</template
                ></small
              ><small v-if="warning.dealFlag"
                >跟进时间：{{
                  warning.dealTime ? formatDate(warning.dealTime) : "未记录"
                }}<br />处理备注：{{ warning.dealRemark || "未填写" }}</small
              >
            </div>
            <span
              >记录值 {{ warning.realVal ?? "—" }} · 阈值
              {{ warning.triggerVal ?? "—" }}</span
            >
            <span
              class="warning-tag"
              :class="{ active: farm.pending.includes(warning) }"
              >{{
                warning.dealFlag === 3
                  ? "天气提醒已解除"
                  : warning.dealFlag === 2
                    ? "待复查"
                    : warning.dealFlag === 1
                      ? "已跟进 · 待复查"
                      : warning.farmerAck === 1
                        ? "已关注"
                        : farm.pending.includes(warning)
                          ? "待关注"
                        : warning.environmentSource === "weather_api"
                          ? "历史参考"
                          : "来源待核实"
              }}</span
            ><button
              v-if="warning.farmerAck !== 1"
              type="button"
              class="warning-ack"
              :disabled="acknowledging === warning.warnId"
              @click="acknowledge(warning.warnId)"
            >
              {{ acknowledging === warning.warnId ? "确认中…" : "已知晓" }}
            </button>
            <span v-else class="warning-ack-done">✓ 已知晓</span>
          </li>
        </ul>
        <button
          v-if="historyLimit < warningRows.length"
          type="button"
          class="text-link"
          @click="historyLimit += 6"
        >
          查看更多记录（{{ warningRows.length - historyLimit }}）
        </button>
      </section>
      <details class="data-warnings observation-history">
        <summary>
          观测明细 <small>{{ history.length }} 条</small>
        </summary>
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
                  {{ formatDate(row.simTime) }}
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
      </details></template
    >
    <div v-else class="data-empty">
      尚未登记田块 <router-link to="/fields">添加田块 ↗</router-link>
    </div>
  </section>
</template>
<style scoped>
.data-alert-summary {
  display: flex;
  align-items: center;
  gap: 14px;
  width: 100%;
  padding: 16px 20px;
  margin: 0 0 20px;
  border: 1px solid #e7d8b5;
  border-radius: 12px;
  background: #faf4e5;
  color: #8b6d36;
  text-align: left;
}
.data-alert-summary span {
  flex: 1;
}
.data-alert-summary b {
  display: block;
  font-size: 14px;
  font-weight: 500;
}
.data-alert-summary small {
  display: block;
  margin-top: 4px;
  font-size: 12px;
  color: #9c8b69;
}
.observation-history summary {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  cursor: pointer;
  font-size: 15px;
  font-weight: 500;
  color: #466553;
  list-style: none;
}
.observation-history summary::-webkit-details-marker {
  display: none;
}
.observation-history summary::after {
  content: "展开";
  font-size: 12px;
  font-weight: 400;
  color: #829286;
}
.observation-history[open] summary::after {
  content: "收起";
}
.observation-history[open] summary {
  margin-bottom: 18px;
}
.warning-controls {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
  margin: 12px 0 18px;
}
.warning-controls select,
.warning-controls button {
  padding: 8px 12px;
  border: 1px solid #dce4dc;
  border-radius: 8px;
  background: #fffefa;
  color: #426354;
  font: inherit;
  font-size: 12px;
}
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
.data-metrics article > svg {
  display: block;
  width: 100%;
  height: 48px;
  margin-top: 6px;
}
.data-metrics header > svg {
  flex: 0 0 18px;
  width: 18px;
  height: 18px;
}
.data-metrics header > span {
  white-space: nowrap;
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
.warning-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
  margin-bottom: 16px;
}
.warning-heading h2,
.warning-heading p {
  margin: 0;
}
.warning-heading p,
.warning-list small {
  color: #65766c;
  font-size: 12px;
}
.warning-heading p {
  margin-top: 6px;
}
.warning-count,
.warning-tag {
  border-radius: 6px;
  background: #edf0eb;
  color: #425a4e;
  padding: 5px 9px;
  font-size: 12px;
  width: fit-content;
}
.warning-tag.active {
  background: #f7ebd3;
  color: #705123;
}
.warning-empty {
  padding: 14px;
  background: #f1f4ee;
  border-radius: 8px;
}
.warning-list {
  padding: 0;
  margin: 0;
  list-style: none;
}
.warning-list li {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(90px, 0.4fr) max-content max-content;
  gap: 12px;
  align-items: center;
  padding: 12px 0;
  border-bottom: 1px solid #e7e7df;
  overflow-wrap: anywhere;
}
.warning-ack {
  border: 1px solid #d8e4d1;
  background: #f5f9ef;
  color: #355e43;
  border-radius: 6px;
  padding: 5px 10px;
  font-size: 12px;
  cursor: pointer;
  white-space: nowrap;
}
.warning-ack:disabled {
  opacity: 0.5;
  cursor: default;
}
.warning-ack-done {
  color: #397852;
  font-size: 12px;
  white-space: nowrap;
}
.warning-list small {
  display: block;
  margin-top: 4px;
}
.warning-history summary {
  cursor: pointer;
  padding: 12px 0;
  color: #3a6151;
}
.warning-history summary span {
  margin-left: 6px;
}
.warning-history button {
  margin-top: 12px;
}
@media (max-width: 540px) {
  .warning-list li {
    grid-template-columns: minmax(0, 1fr) max-content;
    gap: 6px 10px;
  }
  .warning-list li > div {
    grid-column: 1 / -1;
  }
}
</style>
