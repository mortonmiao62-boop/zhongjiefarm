<script setup lang="ts">
import { useFarmStore } from "../stores/farm";
import EnvironmentChart from "../components/EnvironmentChart.vue";
import FarmEnvironmentPanel from "../components/FarmEnvironmentPanel.vue";
const farm = useFarmStore();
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
