<script setup lang="ts">
import { computed } from "vue";
import type { AgentRun } from "../api/runs";
const props = defineProps<{ run: AgentRun; cropId: number }>();
defineEmits<{ (e: "select", id: number): void }>();
const active = computed(() =>
  props.run.planting?.candidates.find((c) => c.cropId === props.cropId),
);
const evidence = computed(() =>
  props.run.evidence.filter((e) => active.value?.evidenceIds.includes(e.id)),
);
</script>
<template>
  <section
    v-if="active"
    class="planting-comparison"
    aria-label="同一地块的候选方案比较"
  >
    <div class="comparison-heading">
      <div>
        <span class="eyebrow">SAME LAND · DIFFERENT POSSIBILITIES</span>
        <h3>同一块地，换一种可能。</h3>
      </div>
      <router-link
        class="text-link"
        :to="{
          path: '/assistant',
          query: { mode: 'planting', run: run.id, edit: '1' },
        }"
        >调整条件重新比较 ↗</router-link
      >
    </div>
    <p class="small-label">
      {{ run.plotCode }} · {{ run.plantingConditions?.region }} ·
      {{ run.plantingConditions?.season }} ·
      {{ run.plantingConditions?.area }} 亩。仅切换外观预览，不修改登记。
    </p>
    <div class="comparison-tabs" role="group" aria-label="切换规划候选">
      <button
        v-for="c in run.planting?.candidates"
        :key="c.cropId"
        :aria-pressed="cropId === c.cropId"
        @click="$emit('select', c.cropId)"
      >
        {{ c.cropName
        }}<small v-if="run.planting?.selectedCropId === c.cropId">
          · 已保存</small
        >
      </button>
    </div>
    <p class="comparison-reason">{{ active.reason }}</p>
    <div class="comparison-facts">
      <div>
        <b>适用前提</b>
        <ul>
          <li v-for="s in active.conditions" :key="s">{{ s }}</li>
        </ul>
      </div>
      <div>
        <b>需要留意</b>
        <ul>
          <li v-for="s in active.risks" :key="s">{{ s }}</li>
        </ul>
      </div>
    </div>
    <details class="comparison-sources">
      <summary>查看此方案的 {{ evidence.length }} 项依据</summary>
      <article v-for="e in evidence" :key="e.id">
        <b>{{ e.title }}</b
        ><small>{{ e.source }}</small>
        <p>{{ e.text }}</p>
        <small>{{ e.scope }}</small>
      </article>
    </details>
  </section>
</template>
<style>
.planting-comparison {
  margin: 0 20px 20px;
  padding: 22px;
  border: 1px solid #d6dfcd;
  border-radius: 12px;
  background: linear-gradient(120deg, #f3f7ec, #fff8ea);
}
.comparison-heading {
  display: flex;
  justify-content: space-between;
  gap: 14px;
  align-items: center;
  flex-wrap: wrap;
}
.comparison-heading h3 {
  margin: 7px 0;
  color: #315b48;
  font-family: var(--serif);
  font-size: 22px;
}
.comparison-heading a {
  font-size: 12px;
}
.planting-comparison > .small-label {
  white-space: normal;
  overflow-wrap: anywhere;
  line-height: 1.8;
}
.comparison-tabs {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  margin: 18px 0 12px;
}
.comparison-tabs button {
  padding: 10px 18px;
  border: 1px solid #cbd4bc;
  background: white;
  color: #3b634c;
  border-radius: 22px;
  font: inherit;
  cursor: pointer;
}
.comparison-tabs button[aria-pressed="true"] {
  background: #345f48;
  color: white;
  border-color: #345f48;
}
.comparison-reason {
  font-size: 13px;
  line-height: 1.8;
}
.comparison-facts {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 18px;
  font-size: 12px;
}
.comparison-facts ul {
  padding-left: 18px;
  line-height: 1.9;
}
.comparison-facts > div:last-child {
  color: #966b31;
}
.comparison-sources {
  font-size: 11px;
  line-height: 1.8;
}
.comparison-sources summary {
  cursor: pointer;
}
.comparison-sources article {
  margin: 12px 0;
  padding: 14px;
  background: #fff;
  border-radius: 7px;
  overflow-wrap: anywhere;
}
.comparison-sources small {
  display: block;
  color: #758679;
}
.comparison-sources p {
  white-space: pre-wrap;
  max-height: 220px;
  overflow: auto;
}

@media (max-width: 600px) {
  .comparison-facts {
    grid-template-columns: 1fr;
    gap: 0;
  }
  .planting-comparison {
    margin: 0 12px 14px;
    padding: 16px;
  }
}
</style>
