<script setup lang="ts">
import type { AgentRun } from "../api/runs";
defineProps<{ basis: NonNullable<AgentRun["adviceBasis"]> }>();
defineEmits<{ (event: "cite", id: string): void }>();
const labels: Record<string, string> = {
  supported: "找到支持资料",
  conditional: "先核实适用条件",
  insufficient: "依据不足",
  conflicting: "资料存在差异",
};
</script>

<template>
  <section class="basis-panel" aria-label="建议依据与适用条件">
    <h3>这些建议，适合我的田吗？</h3>
    <p class="small-label">助手对本轮资料的核对，尚未经农技人员审核。</p>
    <article
      v-for="(item, index) in basis.items"
      :key="index"
      :data-applicability="item.applicability"
    >
      <span class="basis-status">{{
        labels[item.applicability] || "待核实"
      }}</span>
      <h4>{{ item.suggestion }}</h4>
      <p>{{ item.reason }}</p>
      <details>
        <summary>查看资料差异与核实办法</summary>
        <p>{{ item.conflict }}</p>
        <p><b>执行前核实：</b>{{ item.verify }}</p>
        <button
          v-for="id in item.evidenceIds"
          :key="id"
          class="text-link"
          @click="$emit('cite', id)"
        >
          {{ id }}
        </button>
      </details>
    </article>
    <div v-if="basis.missingConditions.length">
      <b>还缺少的条件</b>
      <ul>
        <li v-for="item in basis.missingConditions" :key="item">{{ item }}</li>
      </ul>
    </div>
  </section>
</template>

<style scoped>
.basis-panel {
  margin: 1rem 0;
  padding: 1rem;
  border: 1px solid var(--line, #dbe3dc);
  border-radius: 16px;
}
article {
  padding: 0.85rem 0;
  border-top: 1px solid var(--line, #dbe3dc);
  overflow-wrap: anywhere;
}
h4 {
  margin: 0.45rem 0;
}
.basis-status {
  color: #32634d;
  font-size: 0.82rem;
}
[data-applicability="conflicting"] .basis-status,
[data-applicability="insufficient"] .basis-status {
  color: #9b512d;
}
summary {
  cursor: pointer;
}
button {
  margin-right: 0.65rem;
}
</style>
