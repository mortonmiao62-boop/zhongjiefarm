<script setup lang="ts">
import { computed } from "vue";
import type { AgentRun } from "../api/runs";
import Icon from "./Icon.vue";

const props = defineProps<{ run: AgentRun }>();
const emit = defineEmits<{ (e: "cite", id: string): void }>();

const applicabilityLabels: Record<string, string> = {
  supported: "找到支持资料",
  conditional: "先核实适用条件",
  insufficient: "依据不足",
  conflicting: "资料存在差异",
};

/** 每条建议实际引用到的原始依据——只展示本轮真正用上的资料。 */
const rows = computed(() => {
  const items = props.run.adviceBasis?.items || [];
  if (!items.length) return [];
  const byId = new Map(props.run.evidence.map((e) => [e.id, e]));
  return items.map((item, i) => ({
    key: `${props.run.id}-${i}`,
    suggestion: item.suggestion,
    reason: item.reason,
    applicability: item.applicability,
    sources: item.evidenceIds.map((id) => ({
      id,
      title: byId.get(id)?.title || id,
    })),
  }));
});

/** 现场已知情况——所有结论共同的起点。 */
const facts = computed(() => props.run.plan?.facts || []);
const visible = computed(() => rows.value.length > 0 || facts.value.length > 0);
</script>

<template>
  <section
    v-if="visible"
    class="evidence-chain"
    aria-label="事实到结论的证据链对照"
  >
    <header class="ec-heading">
      <span class="ec-eyebrow">EVIDENCE CHAIN</span>
      <h3>每条结论，都有看得见的来路</h3>
      <p>左侧是本轮实际引用的资料，右侧是据此给出的建议；点击资料可跳回原文。</p>
    </header>

    <div v-if="facts.length" class="ec-facts">
      <span class="ec-facts-label">已知情况</span>
      <ul>
        <li v-for="(fact, i) in facts" :key="'f-' + i">{{ fact }}</li>
      </ul>
    </div>

    <ol class="ec-rows">
      <li
        v-for="(row, i) in rows"
        :key="row.key"
        class="ec-row"
        :data-applicability="row.applicability"
      >
        <span class="ec-index">{{ String(i + 1).padStart(2, "0") }}</span>
        <div class="ec-sources">
          <button
            v-for="source in row.sources"
            :key="source.id"
            type="button"
            class="ec-source"
            :title="`查看原始资料：${source.id}`"
            @click="emit('cite', source.id)"
          >
            <Icon name="book" :size="12" />
            <span>{{ source.title }}</span>
          </button>
          <p v-if="!row.sources.length" class="ec-empty">本轮没有可直接引用的资料</p>
        </div>
        <span class="ec-arrow" aria-hidden="true">→</span>
        <div class="ec-claim">
          <span class="ec-status">{{
            applicabilityLabels[row.applicability] || "待核实"
          }}</span>
          <b>{{ row.suggestion }}</b>
          <p v-if="row.reason">{{ row.reason }}</p>
        </div>
      </li>
    </ol>

    <p class="ec-foot">
      标注“依据不足”或“资料存在差异”的建议，执行前请先核实；本图不是确诊，也不代表已执行。
    </p>
  </section>
</template>

<style scoped>
.evidence-chain {
  margin: 14px 0;
  padding: 16px 18px;
  border: 1px solid var(--line);
  border-left: 3px solid var(--gold);
  border-radius: 12px;
  background: var(--card);
}
.ec-heading {
  margin-bottom: 12px;
}
.ec-eyebrow {
  font-size: 10px;
  letter-spacing: 0.14em;
  color: var(--gold);
  font-weight: 700;
}
.ec-heading h3 {
  margin: 4px 0 2px;
  font-family: var(--serif);
  font-size: 17px;
  color: var(--green-dark);
}
.ec-heading p {
  margin: 0;
  font-size: 12px;
  color: var(--muted);
}
.ec-facts {
  display: flex;
  gap: 8px;
  align-items: flex-start;
  padding: 9px 11px;
  margin-bottom: 12px;
  background: var(--green-light);
  border-radius: 9px;
}
.ec-facts-label {
  flex: none;
  font-size: 11px;
  font-weight: 700;
  line-height: 22px;
  color: var(--green-dark);
}
.ec-facts ul {
  list-style: none;
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin: 0;
  padding: 0;
}
.ec-facts li {
  font-size: 11px;
  color: var(--ink);
  background: var(--card);
  border: 1px solid var(--line);
  border-radius: 6px;
  padding: 3px 8px;
}
.ec-rows {
  list-style: none;
  margin: 0;
  padding: 0;
  display: grid;
  gap: 8px;
}
.ec-row {
  display: grid;
  grid-template-columns: 26px minmax(0, 1fr) 18px minmax(0, 1.15fr);
  gap: 8px;
  align-items: center;
  padding: 10px;
  border: 1px solid var(--line);
  border-radius: 10px;
}
.ec-index {
  align-self: start;
  padding-top: 2px;
  font-family: Georgia, serif;
  font-size: 12px;
  color: var(--gold);
}
.ec-sources {
  display: flex;
  flex-direction: column;
  gap: 5px;
  min-width: 0;
}
.ec-source {
  display: flex;
  align-items: center;
  gap: 6px;
  width: 100%;
  padding: 5px 8px;
  font: inherit;
  font-size: 11px;
  text-align: left;
  color: var(--green-dark);
  background: var(--paper);
  border: 1px solid var(--line);
  border-radius: 7px;
  cursor: pointer;
}
.ec-source span {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.ec-source:hover {
  border-color: var(--gold);
  background: var(--gold-soft, #f7f0df);
}
.ec-source:focus-visible {
  outline: 2px solid var(--gold);
  outline-offset: 1px;
}
.ec-empty {
  margin: 0;
  font-size: 11px;
  color: var(--muted);
}
.ec-arrow {
  color: var(--gold);
  font-size: 16px;
  text-align: center;
}
.ec-claim {
  min-width: 0;
}
.ec-status {
  display: inline-block;
  margin-bottom: 4px;
  padding: 2px 7px;
  font-size: 10px;
  border-radius: 5px;
  color: var(--green-dark);
  background: var(--green-light);
}
.ec-claim b {
  display: block;
  font-size: 12px;
  line-height: 1.5;
  color: var(--ink);
}
.ec-claim p {
  margin: 3px 0 0;
  font-size: 11px;
  line-height: 1.5;
  color: var(--muted);
}
.ec-row[data-applicability="conditional"] {
  border-color: #e4d3ae;
  background: #fffdf7;
}
.ec-row[data-applicability="conditional"] .ec-status {
  color: #8a6a2f;
  background: #fff0d0;
}
.ec-row[data-applicability="insufficient"] .ec-status,
.ec-row[data-applicability="conflicting"] .ec-status {
  color: #9b512d;
  background: #fbece6;
}
.ec-foot {
  margin: 10px 0 0;
  font-size: 11px;
  color: var(--muted);
}
@media (max-width: 720px) {
  .ec-row {
    grid-template-columns: 22px minmax(0, 1fr);
  }
  .ec-arrow {
    display: none;
  }
  .ec-claim {
    grid-column: 2;
  }
  .ec-facts {
    flex-direction: column;
  }
}
</style>
