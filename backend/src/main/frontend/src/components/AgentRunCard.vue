<script setup lang="ts">
import { ref, watch } from "vue";
import { runs, type AgentRun, isRunning, statusName } from "../api/runs";
import InspectionPanel from "./InspectionPanel.vue";
import AdviceBasisPanel from "./AdviceBasisPanel.vue";
import MessageBubble from "./MessageBubble.vue";
import Icon from "./Icon.vue";
import FollowUpCard from "./FollowUpCard.vue";
import PlantingRecommendations from "./PlantingRecommendations.vue";
const props = defineProps<{ run: AgentRun; busy: boolean }>();
const emit = defineEmits<{
  (e: "confirm", remark: string): void;
  (e: "cancel"): void;
  (e: "refresh"): void;
  (e: "restore"): void;
  (e: "record-action", index: number): void;
  (e: "saved", run: AgentRun): void;
  (e: "answer", answers: Record<string, string>): void;
}>();
const remark = ref("");
const savingCare = ref(false),
  careError = ref("");
async function saveCare() {
  savingCare.value = true;
  careError.value = "";
  try {
    emit(
      "saved",
      await runs.saveCare(props.run.id, props.run.plan!.revision, remark.value),
    );
  } catch (e) {
    careError.value = (e as Error).message;
  } finally {
    savingCare.value = false;
  }
}
watch(
  () => [props.run.id, props.run.plan?.remark],
  () => {
    remark.value = props.run.plan?.remark || "";
  },
  { immediate: true },
);
const orderStatus = (n: number) =>
  ["待处理", "处理中", "已完成", "已取消"][n] || "待核实";
function showEvidence(id: string) {
  const el = document.getElementById(
    `evidence-${props.run.id}-${id}`,
  ) as HTMLDetailsElement | null;
  if (!el) return;
  el.open = true;
  el.scrollIntoView({
    block: "center",
    behavior: matchMedia("(prefers-reduced-motion: reduce)").matches
      ? "auto"
      : "smooth",
  });
  el.querySelector("summary")?.focus();
}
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
    <section v-if="run.changes?.length" class="revision-changes">
      <b>这一轮补充了什么</b>
      <ul>
        <li v-for="change in run.changes" :key="change">{{ change }}</li>
      </ul>
      <small>建议依据当前条件重新生成，上一轮记录仍保留。</small>
    </section>
    <MessageBubble role="user" :content="run.question" />
    <p v-if="run.hasImage && !run.feedback" class="small-label">
      已附作物照片 · 原图未保存，分析新照片需重新上传
    </p>
    <details class="tool-details" :open="isRunning(run)">
      <summary>
        {{ isRunning(run) ? "正在处理你的问题" : "查看使用了哪些资料与工具" }} ·
        {{ run.steps.length }} 步
      </summary>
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
            ><small>{{ step.summary || "正在执行…" }}</small
            ><small v-if="step.purpose">用途：{{ step.purpose }}</small
            ><button
              v-for="id in step.evidenceIds || []"
              :key="id"
              class="text-link"
              @click="showEvidence(id)"
            >
              查看本步数据 · {{ id }}
            </button></span
          ><small v-if="step.finishedAt"
            >{{
              ((step.finishedAt - step.startedAt) / 1000).toFixed(1)
            }}s</small
          >
        </li>
      </ol>
    </details>
    <div v-if="isRunning(run)" class="thinking" role="status">
      <span class="loading-orbit"></span
      >{{
        run.steps.find((s) => s.status === "running")?.label || "正在整理建议…"
      }}<button class="text-link" :disabled="busy" @click="emit('cancel')">
        停止分析
      </button>
    </div>
    <p v-if="run.error" class="error-banner" role="alert">{{ run.error }}</p>
    <button
      v-if="
        run.mode !== 'review' && ['failed', 'cancelled'].includes(run.status)
      "
      class="button secondary"
      :disabled="busy"
      @click="emit('restore')"
    >
      恢复问题和输入，重新分析
    </button>
    <p v-if="isRunning(run) && run.answer" class="small-label" role="status">
      正在生成 · 内容尚未经完整核对，请等待本轮结束
    </p>
    <MessageBubble
      v-if="run.answer"
      role="assistant"
      :content="run.answer"
      :citations="run.evidence.map((e) => e.id)"
      :citation-prefix="run.id"
      @cite="showEvidence"
    />
    <FollowUpCard :run="run" :busy="busy" @answer="emit('answer', $event)" />
    <PlantingRecommendations
      v-if="run.mode === 'planting'"
      :run="run"
      :busy="busy"
      @saved="$emit('saved', $event)"
      @cite="showEvidence"
    />
    <p v-if="run.degraded" class="degraded-note">
      部分步骤未完整完成，请留意工具错误和证据缺失。
    </p>
    <section v-if="run.photoQuality && !isRunning(run)" class="photo-quality">
      <h3>照片是否足够清楚？</h3>
      <p>
        {{
          run.photoQuality.status === "usable"
            ? "可以观察局部线索，仍不能单凭照片确诊。"
            : "这张照片需要补充，尚未用于症状判断。"
        }}
      </p>
      <ul v-if="run.photoQuality.retake.length">
        <li v-for="tip in run.photoQuality.retake" :key="tip">{{ tip }}</li>
      </ul>
    </section>
    <AdviceBasisPanel
      v-if="run.adviceBasis && !isRunning(run)"
      :basis="run.adviceBasis"
      @cite="showEvidence"
    />
    <details v-if="run.retrievals?.length" class="retrieval-log">
      <summary>查看 {{ run.retrievals.length }} 次真实检索</summary>
      <article v-for="(search, i) in run.retrievals" :key="i">
        <b>{{ search.query }}</b>
        <p v-if="search.outcome === 'empty'">
          这次没有找到可用依据，不表示作物没有问题。可补充生育期、症状部位或具体管理条件后再查。
        </p>
        <p v-else-if="search.fallback">
          本轮使用本地兜底资料，云端依据未完整取得；建议仍需核对适用条件。
        </p>
        <p>
          {{ search.method }} · {{ search.status }} · {{ search.matchCount }} 条
          · {{ search.elapsedMs }}ms
        </p>
      </article>
    </details>
    <section v-if="run.evidence.length" class="evidence-list">
      <h3>
        这次判断的依据 <small>{{ run.evidence.length }} 项</small>
      </h3>
      <details
        v-for="e in run.evidence"
        :key="e.id"
        :id="`evidence-${run.id}-${e.id}`"
      >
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
        <p
          v-if="e.documentId || e.page || e.retrievalScore != null"
          class="small-label"
        >
          文档 {{ e.documentId || "未提供标识"
          }}<span v-if="e.page"> · 页 / 位置 {{ e.page }}</span
          ><span v-if="e.retrievalScore != null">
            · 检索相关性
            {{ e.retrievalScore.toFixed(3) }}（不是诊断置信度）</span
          >
        </p>
        <p class="evidence-scope">{{ e.scope }}</p>
        <p v-if="e.publishedAt || e.reviewedAt" class="small-label">
          资料发布：{{ e.publishedAt || "未注明" }} · 来源核对：{{
            e.reviewedAt || "未注明"
          }}
        </p>
        <ul v-if="e.applicabilityNotes?.length" class="small-label">
          <li v-for="note in e.applicabilityNotes" :key="note">{{ note }}</li>
        </ul>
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
    <InspectionPanel
      :run="run"
      :busy="busy"
      @reviewed="emit('saved', $event)"
      @cite="showEvidence"
    />
    <section v-if="run.plan" class="care-plan">
      <span class="eyebrow"
        >MY FIELD NOTES ·
        {{
          run.plan.purpose === "management"
            ? "我的日常管理建议"
            : "我的田间观察清单"
        }}</span
      >
      <h3>{{ run.plan.title }}</h3>
      <p>地块：{{ run.plotCode }} · 按步骤自己检查，有变化再补充记录。</p>
      <router-link
        v-if="run.plotId != null"
        class="text-link"
        :to="{ path: '/', query: { plot: String(run.plotId) } }"
        >回到这块田查看数据 →</router-link
      >
      <section v-if="run.plan.facts?.length">
        <h4>已经知道的情况</h4>
        <ul>
          <li v-for="fact in run.plan.facts" :key="fact">{{ fact }}</li>
        </ul>
      </section>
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
      <h4>今天先做什么</h4>
      <section v-if="run.plan.prerequisites?.length">
        <h4>先确认这些条件</h4>
        <ul>
          <li v-for="condition in run.plan.prerequisites" :key="condition">
            {{ condition }}
          </li>
        </ul>
      </section>
      <ol>
        <li v-for="(s, index) in run.plan.actions" :key="s">
          {{ s }}
          <button
            v-if="
              ['awaiting_confirmation', 'care_saved', 'completed'].includes(
                run.status,
              )
            "
            type="button"
            class="text-link"
            :disabled="busy"
            @click="emit('record-action', index)"
          >
            记录这一步的实际情况
          </button>
        </li>
      </ol>
      <section v-if="run.plan.whenToReview" class="care-review-time">
        <h4>什么时候再看看</h4>
        <p>{{ run.plan.whenToReview }}</p>
      </section>
      <section v-if="run.plan.seekHelpIf" class="care-help-signals">
        <h4>出现这些情况，请找当地农技人员</h4>
        <p>{{ run.plan.seekHelpIf }}</p>
      </section>
      <p class="small-label">引用：{{ run.plan.evidenceIds.join(" · ") }}</p>
      <template v-if="run.status === 'awaiting_confirmation'"
        ><label class="plan-remark"
          >给自己留个提醒（选填，最多 200 字）<textarea
            v-model="remark"
            maxlength="200"
            rows="3"
            :disabled="busy"
          />
        </label>
        <p class="small-label">
          保存为自己的{{
            run.plan.purpose === "management" ? "管理建议" : "观察清单"
          }}，不会创建服务工单，也不代表已经执行农事。
        </p>
        <p v-if="careError" class="error-banner" role="alert">
          {{ careError }}
        </p>
        <button
          class="button primary"
          :disabled="busy || savingCare"
          @click="saveCare"
        >
          {{
            savingCare
              ? "正在保存…"
              : run.plan.purpose === "management"
                ? "保存我的管理建议"
                : "保存我的观察清单"
          }}
        </button>
        <details class="optional-assistance">
          <summary>需要人工协助？（可选）</summary>
          <p>
            仅当平台有人受理时使用。提交请求不代表已安排人员，不影响自己记录与继续咨询。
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
          </div>
        </details></template
      >
      <p v-if="run.careSavedAt" class="care-saved" role="status">
        已保存到你的任务记录，未申请人工服务。{{ run.careNote }}
      </p>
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
      <span v-if="run.usageAvailable"
        >文本 Token：输入 {{ run.inputTokens }} / 输出 {{ run.outputTokens }} ·
      </span>
      模型请求 {{ run.modelCalls }} 次 · 工具调用 {{ run.toolCalls }} 次 · 任务
      {{ run.id.slice(0, 8) }}
    </footer>
  </article>
</template>

<style>
.revision-changes {
  background: #fff5df;
  padding: 16px 20px;
  border-radius: 8px;
  font-size: 12px;
  color: #886535;
  margin: 12px 0;
}
.revision-changes ul {
  padding-left: 16px;
  line-height: 1.8;
}
.citation-link {
  text-decoration: underline;
  text-underline-offset: 3px;
}
.evidence-list details {
  scroll-margin-top: 90px;
}
.evidence-list details:focus-within {
  outline: 2px solid #779c8c;
}
.retrieval-log {
  margin: 18px 0;
  padding: 14px;
  background: #f0f5f8;
  border-radius: 8px;
  font-size: 11px;
}
.retrieval-log summary {
  cursor: pointer;
}
.retrieval-log article {
  margin-top: 12px;
  overflow-wrap: anywhere;
}
</style>
