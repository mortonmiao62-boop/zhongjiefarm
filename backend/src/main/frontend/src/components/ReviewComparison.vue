<script setup lang="ts">
import type { ReviewAssessment } from "../api/runs";
defineProps<{ rows: NonNullable<ReviewAssessment["actionReviews"]> }>();
defineEmits<{ (e: "cite", id: string): void }>();
const labels: Record<string, string> = {
  keep: "保留建议",
  adjust: "调整建议",
  pause: "暂缓执行",
  verify: "先补充核实",
};
</script>
<template>
  <section v-if="rows.length" class="review-comparison">
    <h4>上次建议 → 实际情况 → 这次怎么做</h4>
    <article v-for="(row, index) in rows" :key="index" class="comparison-row">
      <div>
        <small>上次建议</small>
        <p>{{ row.previousAction }}</p>
      </div>
      <div>
        <small>这次实际自报</small>
        <p>{{ row.observation }}</p>
      </div>
      <div>
        <small>{{ labels[row.decision] || "待核实" }}</small>
        <p>{{ row.nextAction }}</p>
        <p class="small-label">{{ row.reason }}</p>
        <button
          v-for="id in row.evidenceIds"
          :key="id"
          class="text-link"
          @click="$emit('cite', id)"
        >
          {{ id }}
        </button>
      </div>
    </article>
  </section>
</template>
<style scoped>
.comparison-row {
  display: grid;
  grid-template-columns: 1fr 1fr 1.2fr;
  gap: 12px;
  border-top: 1px solid #dce4d5;
  padding: 14px 0;
}
.comparison-row div {
  min-width: 0;
  overflow-wrap: anywhere;
}
.comparison-row small {
  font-weight: 600;
  color: #52684c;
}
.comparison-row p {
  margin: 8px 0;
}
button {
  margin-right: 8px;
}
@media (max-width: 700px) {
  .comparison-row {
    grid-template-columns: 1fr;
  }
  .comparison-row div {
    border-left: 2px solid #dce4d5;
    padding-left: 12px;
  }
}
</style>
