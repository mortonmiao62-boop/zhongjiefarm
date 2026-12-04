<script setup lang="ts">
import { computed } from "vue";
import type { AgentRun } from "../api/runs";
import Icon from "./Icon.vue";

const props = defineProps<{ run: AgentRun }>();

const verdictLabels: Record<string, string> = {
  more_supported: "证据更支持",
  less_supported: "支持减弱",
  uncertain: "仍不确定",
  needs_expert: "需专业核实",
};

/** 上一轮遗留的假设——时间轴的起点。review run 会从原 run 复制过来。 */
const prior = computed<string[]>(() => {
  const feedback = props.run.feedback;
  return feedback?.priorHypotheses?.length ? feedback.priorHypotheses : [];
});

/** 现场复查新增的事实——推动判断变化的证据。 */
const facts = computed<string[]>(() => props.run.review?.facts || []);

/** 本轮对每个假设的逐项判定——时间轴的收敛结果。 */
const verdicts = computed(() => props.run.review?.hypotheses || []);

const visible = computed(
  () =>
    props.run.mode === "review" &&
    props.run.status === "review_ready" &&
    (prior.value.length > 0 ||
      facts.value.length > 0 ||
      verdicts.value.length > 0),
);
</script>

<template>
  <section
    v-if="visible"
    class="hypothesis-timeline"
    aria-label="假设演化时间轴"
  >
    <header class="ht-heading">
      <span class="ht-eyebrow">HYPOTHESIS EVOLUTION</span>
      <h3>判断是怎么一步步收敛的？</h3>
      <p>现场补充的证据，逐项修正了上一轮的假设。</p>
    </header>

    <ol class="ht-track">
      <li v-if="prior.length" class="ht-stage">
        <span class="ht-marker ht-marker-prior"><Icon name="spark" :size="14" /></span>
        <div class="ht-body">
          <b>初判 · 待核实的原因</b>
          <ul class="ht-list">
            <li v-for="(h, i) in prior" :key="'p-' + i">{{ h }}</li>
          </ul>
        </div>
      </li>

      <li v-if="facts.length" class="ht-stage">
        <span class="ht-marker ht-marker-fact"><Icon name="camera" :size="14" /></span>
        <div class="ht-body">
          <b>现场补充 · 新证据</b>
          <ul class="ht-list">
            <li v-for="(f, i) in facts" :key="'f-' + i">{{ f }}</li>
          </ul>
        </div>
      </li>

      <li v-if="verdicts.length" class="ht-stage ht-stage-final">
        <span class="ht-marker ht-marker-verdict"><Icon name="check" :size="14" /></span>
        <div class="ht-body">
          <b>复核后 · 逐项收敛</b>
          <ul class="ht-verdicts">
            <li
              v-for="(h, i) in verdicts"
              :key="'v-' + i"
              :data-state="h.status"
            >
              <span class="ht-badge">{{ verdictLabels[h.status] || "需核实" }}</span>
              <div class="ht-verdict-text">
                <b>{{ h.hypothesis }}</b>
                <p>{{ h.reason }}</p>
              </div>
            </li>
          </ul>
        </div>
      </li>
    </ol>

    <p class="ht-foot">
      这是基于当前证据的复核，不是确诊；条件变化后需重新分析。
    </p>
  </section>
</template>

<style scoped>
.hypothesis-timeline {
  margin: 14px 0;
  padding: 16px 18px;
  border: 1px solid var(--line);
  border-radius: 12px;
  background: linear-gradient(180deg, var(--card), var(--green-light));
}
.ht-heading {
  margin-bottom: 14px;
}
.ht-eyebrow {
  font-size: 10px;
  letter-spacing: 0.14em;
  color: var(--gold);
  font-weight: 700;
}
.ht-heading h3 {
  margin: 4px 0 2px;
  font-family: var(--serif);
  font-size: 17px;
  color: var(--green-dark);
}
.ht-heading p {
  margin: 0;
  font-size: 12px;
  color: var(--muted);
}
.ht-track {
  list-style: none;
  margin: 0;
  padding: 0;
}
.ht-stage {
  position: relative;
  display: grid;
  grid-template-columns: 28px 1fr;
  gap: 10px;
  padding-bottom: 14px;
}
.ht-stage:not(:last-child)::before {
  content: "";
  position: absolute;
  left: 13px;
  top: 28px;
  bottom: 0;
  width: 1px;
  background: var(--line);
}
.ht-stage:last-child {
  padding-bottom: 0;
}
.ht-marker {
  position: relative;
  z-index: 1;
  width: 28px;
  height: 28px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  border: 1px solid var(--line);
  background: var(--card);
  color: var(--muted);
}
.ht-marker-fact {
  color: var(--gold);
  border-color: var(--gold);
}
.ht-marker-verdict {
  color: #ffffff;
  background: var(--green);
  border-color: var(--green);
}
.ht-body > b {
  display: block;
  font-size: 13px;
  color: var(--green-dark);
  margin: 4px 0 6px;
}
.ht-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}
.ht-list li {
  font-size: 12px;
  color: var(--ink);
  background: var(--paper);
  border: 1px solid var(--line);
  border-radius: 8px;
  padding: 4px 10px;
}
.ht-verdicts {
  list-style: none;
  margin: 0;
  padding: 0;
  display: grid;
  gap: 8px;
}
.ht-verdicts > li {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 8px 10px;
  border-radius: 9px;
  background: var(--card);
  border: 1px solid var(--line);
}
.ht-badge {
  flex: none;
  font-size: 11px;
  font-weight: 700;
  padding: 3px 8px;
  border-radius: 6px;
  color: var(--muted);
  background: var(--paper);
  white-space: nowrap;
}
.ht-verdicts > li[data-state="more_supported"] .ht-badge {
  color: #ffffff;
  background: var(--green);
}
.ht-verdicts > li[data-state="less_supported"] .ht-badge {
  color: #ffffff;
  background: var(--red);
}
.ht-verdicts > li[data-state="uncertain"] .ht-badge {
  color: var(--green-dark);
  background: var(--gold);
}
.ht-verdicts > li[data-state="needs_expert"] .ht-badge {
  color: var(--muted);
  background: var(--green-light);
  border: 1px solid var(--line);
}
.ht-verdict-text b {
  display: block;
  font-size: 12px;
  color: var(--ink);
}
.ht-verdict-text p {
  margin: 2px 0 0;
  font-size: 11px;
  line-height: 1.5;
  color: var(--muted);
}
.ht-foot {
  margin: 12px 0 0;
  font-size: 11px;
  color: var(--muted);
}
</style>
