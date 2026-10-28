<script setup lang="ts">
import { computed, ref, watch } from "vue";
import { useFarmStore } from "../stores/farm";
import { weatherSource } from "../utils/environment";
import FarmEnvironmentPanel from "../components/FarmEnvironmentPanel.vue";
const farm = useFarmStore();
const count = ref(12);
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
    <template v-if="farm.selected"
      ><FarmEnvironmentPanel />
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
