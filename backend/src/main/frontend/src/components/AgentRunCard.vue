<script setup lang="ts">
import { ref, watch } from "vue";
import { type AgentRun, isRunning, statusName } from "../api/runs";
import MessageBubble from "./MessageBubble.vue";
import Icon from "./Icon.vue";
import PlantingRecommendations from "./PlantingRecommendations.vue";
const props = defineProps<{ run: AgentRun; busy: boolean }>();
const emit = defineEmits<{
  (e: "confirm", remark: string): void;
  (e: "cancel"): void;
  (e: "refresh"): void;
  (e: "saved", run: AgentRun): void;
}>();
const remark = ref("");
watch(
  () => [props.run.id, props.run.plan?.remark],
  () => {
    remark.value = props.run.plan?.remark || "";
  },
  { immediate: true },
);
const orderStatus = (n: number) =>
  ["待处理", "处理中", "已完成", "已取消"][n] || "待核实";
function pretty(text: string) {
  try {
    return JSON.stringify(JSON.parse(text), null, 2);
  } catch {
    return text;
  }
}
</script>
<template>
  <article class="run-card">
    <div class="run-heading">
      <span class="outlined-label" :data-status="run.status">{{
        statusName(run.status)
      }}</span
      ><small>{{ run.plotCode }} · {{ run.cropName }}</small>
    </div>
    <MessageBubble role="user" :content="run.question" />
    <p v-if="run.hasImage" class="small-label">
      已附作物照片 · 原图未保存，分析新照片需重新上传
    </p>
    <ol class="run-progress" aria-label="真实工具执行进度">
      <li v-for="(step, i) in run.steps" :key="i" :class="step.status">
        <Icon
          :name="
            step.status === 'success'
              ? 'check'
              : step.status === 'error'
                ? 'alert'
                : 'clock'
          "
          :size="16"
        /><span
          ><b>{{ step.label }}</b
          ><small>{{ step.summary || "正在执行…" }}</small></span
        ><small v-if="step.finishedAt"
          >{{ ((step.finishedAt - step.startedAt) / 1000).toFixed(1) }}s</small
        >
      </li>
    </ol>
    <div v-if="isRunning(run)" class="thinking" role="status">
      <span class="loading-orbit"></span>正在读取和分析。<button
        class="text-link"
        :disabled="busy"
        @click="emit('cancel')"
      >
        停止分析
      </button>
    </div>
    <p v-if="run.error" class="error-banner" role="alert">{{ run.error }}</p>
    <MessageBubble v-if="run.answer" role="assistant" :content="run.answer" />
    <PlantingRecommendations
      v-if="run.mode === 'planting'"
      :run="run"
      :busy="busy"
      @saved="$emit('saved', $event)"
    />
    <p v-if="run.degraded" class="degraded-note">
      部分步骤未完整完成，请留意工具错误和证据缺失。
    </p>
    <section v-if="run.evidence.length" class="evidence-list">
      <h3>
        这次判断的依据 <small>{{ run.evidence.length }} 项</small>
      </h3>
      <details v-for="e in run.evidence" :key="e.id">
        <summary>
          <span class="evidence-id">{{ e.id }}</span
          >{{ e.title }}
        </summary>
        <p class="small-label">
          {{ e.source }} · {{ new Date(e.collectedAt).toLocaleString("zh-CN") }}
        </p>
        <pre v-if="['field', 'environment'].includes(e.kind)">{{
          pretty(e.text)
        }}</pre>
        <p v-else>{{ e.text }}</p>
        <p class="evidence-scope">{{ e.scope }}</p>
        <a
          v-if="e.url?.startsWith('https://')"
          :href="e.url"
          target="_blank"
          rel="noopener noreferrer"
          class="text-link"
          >查看原始资料 ↗</a
        >
      </details>
    </section>
    <section v-if="run.plan" class="care-plan">
      <span class="eyebrow">FIELD ACTION · 人工巡查</span>
      <h3>{{ run.plan.title }}</h3>
      <p>地块：{{ run.plotCode }} · 服务：{{ run.plan.serviceType }}</p>
      <div v-if="run.plan.hypotheses.length">
        <h4>待核实的可能原因</h4>
        <ul>
          <li v-for="s in run.plan.hypotheses" :key="s">{{ s }}</li>
        </ul>
      </div>
      <div v-if="run.plan.missingInfo.length">
        <h4>需要补充的信息</h4>
        <ul>
          <li v-for="s in run.plan.missingInfo" :key="s">{{ s }}</li>
        </ul>
      </div>
      <h4>现场观察与记录步骤</h4>
      <ol>
        <li v-for="s in run.plan.actions" :key="s">{{ s }}</li>
      </ol>
      <p class="small-label">引用：{{ run.plan.evidenceIds.join(" · ") }}</p>
      <template v-if="run.status === 'awaiting_confirmation'"
        ><label class="plan-remark"
          >提交给巡查人员的备注（可修改，最多 200 字）<textarea
            v-model="remark"
            maxlength="200"
            rows="3"
            :disabled="busy"
          />
        </label>
        <p class="small-label">
          确认后仅创建人工巡查工单，不会启动设备、施肥或喷药。草案有效期 24
          小时。
        </p>
        <div class="plan-buttons">
          <button
            class="button primary"
            :disabled="busy || !remark.trim()"
            @click="emit('confirm', remark)"
          >
            {{ busy ? "正在处理…" : "确认并创建巡查工单" }}</button
          ><button
            class="button secondary"
            :disabled="busy"
            @click="emit('cancel')"
          >
            放弃草案
          </button>
        </div></template
      >
      <div v-if="run.order" class="order-receipt" role="status">
        <Icon name="check" :size="20" />
        <div>
          <b
            >工单 #{{ run.order.orderId }} ·
            {{ orderStatus(run.order.orderStatus) }}</b
          >
          <p>{{ run.order.remark }}</p>
          <p v-if="run.order.dealRemark">
            处理记录：{{ run.order.dealRemark }}
          </p>
          <small>创建成功不代表现场作业已完成。</small>
        </div>
        <button class="text-link" :disabled="busy" @click="emit('refresh')">
          刷新状态
        </button>
      </div>
    </section>
    <footer class="run-meta">
      模型请求 {{ run.modelCalls }} 次 · 工具调用 {{ run.toolCalls }} 次 · 任务
      {{ run.id.slice(0, 8) }}
    </footer>
  </article>
</template>
