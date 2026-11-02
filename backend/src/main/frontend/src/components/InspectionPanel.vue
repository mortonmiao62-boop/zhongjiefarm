<script setup lang="ts">
import { computed, reactive, ref, watch, onBeforeUnmount, nextTick } from "vue";
import { runs, isRunning, type AgentRun, type PhotoInput } from "../api/runs";
import ImageUpload from "./ImageUpload.vue";
import ReviewComparison from "./ReviewComparison.vue";
const props = defineProps<{ run: AgentRun; busy: boolean }>();
const emit = defineEmits<{
  (e: "reviewed", run: AgentRun): void;
  (e: "cite", id: string): void;
}>();
const open = ref(false),
  saving = ref(false),
  error = ref(""),
  previous = ref<AgentRun>(),
  sourceError = ref("");
const photos = ref<(PhotoInput & { key: string })[]>([]);
const observation = reactive({
  symptomPart: "未检查",
  rootZone: "未检查",
  pestSigns: "未检查",
  trend: "首次记录",
  notes: "",
});
const checks = ref<{ action: string; result: string; note: string }[]>([]);
function localTime(value = Date.now()) {
  const d = new Date(value);
  return new Date(value - d.getTimezoneOffset() * 60000)
    .toISOString()
    .slice(0, 16);
}
const observedAt = ref(localTime());
const inspectionForm = ref<HTMLFormElement>();
async function openForReview(seed = "") {
  if (!enabled.value || props.busy || saving.value) return;
  if (!observation.notes.trim() && seed) observation.notes = seed;
  open.value = true;
  await nextTick();
  inspectionForm.value?.scrollIntoView({
    block: "center",
    behavior: matchMedia("(prefers-reduced-motion:reduce)").matches
      ? "auto"
      : "smooth",
  });
  inspectionForm.value
    ?.querySelector<HTMLTextAreaElement>("textarea")
    ?.focus({ preventScroll: true });
}
defineExpose({ openForReview });
let submissionId = crypto.randomUUID(),
  fingerprint = "",
  version = 0;
const enabled = computed(
  () =>
    props.run.mode !== "planting" &&
    [
      "needs_input",
      "awaiting_confirmation",
      "completed",
      "review_ready",
      "care_saved",
    ].includes(props.run.status),
);
const labels: Record<string, string> = {
  more_supported: "支持增加",
  less_supported: "支持减少",
  uncertain: "仍不确定",
  needs_expert: "需专业核实",
};
const date = (value: number) => new Date(value).toLocaleString("zh-CN");
const photoUrl = (run: AgentRun, id: string) =>
  `/web/ai/runs/${encodeURIComponent(run.id)}/photos/${encodeURIComponent(id)}`;
watch(
  () => props.run.id,
  async () => {
    const v = ++version;
    open.value = false;
    error.value = "";
    previous.value = undefined;
    sourceError.value = "";
    saving.value = false;
    photos.value = [];
    submissionId = crypto.randomUUID();
    fingerprint = "";
    observedAt.value = localTime();
    Object.assign(observation, {
      symptomPart: "未检查",
      rootZone: "未检查",
      pestSigns: "未检查",
      trend: "首次记录",
      notes: "",
    });
    const actions = props.run.plan?.actions.length
      ? props.run.plan.actions
      : props.run.review?.actionReviews?.length
        ? props.run.review.actionReviews.map((row) => row.nextAction)
        : props.run.review?.nextActions.length
          ? props.run.review.nextActions
          : props.run.feedback?.checks.map((c) => c.action) || [
              "观察叶片部位和形态",
              "查看根区积水及土壤表面情况",
              "查看叶背可见虫害线索",
            ];
    checks.value = actions.map((action) => ({
      action,
      result: "未检查",
      note: "",
    }));
    if (props.run.mode === "review" && props.run.previousRunId)
      try {
        const r = await runs.get(props.run.previousRunId);
        if (v === version) previous.value = r;
      } catch {
        if (v === version)
          sourceError.value =
            "上一轮记录暂时无法读取，可稍后刷新；本轮现场记录仍保留。";
      }
  },
  { immediate: true },
);
onBeforeUnmount(() => {
  ++version;
});
function addPhoto() {
  if (photos.value.length < 3)
    photos.value.push({
      key: crypto.randomUUID(),
      base64: "",
      angle: ["整株", "叶片正面", "叶背"][photos.value.length],
      capturedAt: Date.now(),
    });
}
async function submit() {
  if (saving.value || props.busy) return;
  error.value = "";
  if (photos.value.some((p) => !p.base64)) {
    error.value = "请为每个照片位置选择图片，或移除空位置。";
    return;
  }
  const body = {
    ...observation,
    observedAt: new Date(observedAt.value).getTime(),
    checks: checks.value.map((c, index) => ({
      index,
      result: c.result,
      note: c.note,
    })),
  };
  if (!Number.isFinite(body.observedAt)) {
    error.value = "请选择观察时间。";
    return;
  }
  const selected = photos.value.map(({ base64, angle, capturedAt }) => ({
    base64,
    angle,
    capturedAt,
  }));
  const encoded = JSON.stringify({ body, selected });
  if (fingerprint && fingerprint !== encoded)
    submissionId = crypto.randomUUID();
  fingerprint = encoded;
  const v = version;
  saving.value = true;
  try {
    const run = await runs.submitObservation(
      props.run,
      submissionId,
      body,
      selected,
    );
    if (v === version) emit("reviewed", run);
  } catch (e) {
    if (v === version) error.value = (e as Error).message;
  } finally {
    if (v === version) saving.value = false;
  }
}
async function retry() {
  const v = version;
  saving.value = true;
  error.value = "";
  try {
    const r = await runs.retryReview(props.run.id);
    if (v === version) emit("reviewed", r);
  } catch (e) {
    if (v === version) error.value = (e as Error).message;
  } finally {
    if (v === version) saving.value = false;
  }
}
</script>
<template>
  <section v-if="run.mode !== 'planting'" class="inspection-panel">
    <section v-if="run.feedback" class="observation-receipt">
      <span class="eyebrow">FIELD NOTES · USER REPORTED</span>
      <h3>现场记录已保存</h3>
      <p>
        观察时间（用户填写）：{{ date(run.feedback.observedAt)
        }}<br />提交时间：{{ date(run.feedback.submittedAt) }}
      </p>
      <dl class="observation-grid">
        <div
          v-for="[label, value] in [
            ['症状部位', run.feedback.symptomPart],
            ['根区情况', run.feedback.rootZone],
            ['虫害线索', run.feedback.pestSigns],
            ['变化情况', run.feedback.trend],
          ]"
          :key="label"
        >
          <dt>{{ label }}</dt>
          <dd>{{ value }}</dd>
        </div>
      </dl>
      <p v-if="run.feedback.notes" class="observation-notes">
        {{ run.feedback.notes }}
      </p>
      <ul class="inspection-check-receipt">
        <li v-for="(c, i) in run.feedback.checks" :key="i">
          <b>{{ c.result }}</b> · {{ c.action
          }}<small v-if="c.note">{{ c.note }}</small>
        </li>
      </ul>
      <p class="small-label">
        你填写的情况与图片都是判断线索。保存记录不代表已经执行农事或问题已经解决。
      </p>
      <div
        v-if="run.feedback.photos.length || previous?.feedback?.photos.length"
        class="photo-comparison"
      >
        <section v-if="previous?.feedback?.photos.length">
          <h4>上一轮照片</h4>
          <figure v-for="p in previous.feedback.photos" :key="p.id">
            <img
              :src="photoUrl(previous, p.id)"
              :alt="`上一轮${p.angle}照片`"
              loading="lazy"
            />
            <figcaption>
              {{ p.angle }} · {{ date(p.capturedAt) }}（用户填写）
              <p v-if="p.quality">
                {{
                  p.quality.status === "usable"
                    ? "局部可见，不能单凭照片确诊"
                    : "未用于图片症状判断"
                }}
                · {{ p.quality.observation }}
              </p>
              <ul v-if="p.quality?.retake.length">
                <li v-for="tip in p.quality.retake" :key="tip">{{ tip }}</li>
              </ul>
            </figcaption>
          </figure>
        </section>
        <section v-if="run.feedback.photos.length">
          <h4>本轮补拍</h4>
          <figure v-for="p in run.feedback.photos" :key="p.id">
            <img
              :src="photoUrl(run, p.id)"
              :alt="`本轮${p.angle}照片`"
              loading="lazy"
            />
            <figcaption>
              {{ p.angle }} · {{ date(p.capturedAt) }}（用户填写）
              <p v-if="p.quality">
                {{
                  p.quality.status === "usable"
                    ? "局部可见，不能单凭照片确诊"
                    : "未用于图片症状判断"
                }}
                · {{ p.quality.observation }}
              </p>
              <ul v-if="p.quality?.retake.length">
                <li v-for="tip in p.quality.retake" :key="tip">{{ tip }}</li>
              </ul>
            </figcaption>
          </figure>
        </section>
      </div>
      <p
        v-if="previous && !previous.feedback?.photos.length"
        class="small-label"
      >
        上一轮未保存现场原图，仅可对照文字记录，不能据此声称照片改善。
      </p>
      <p v-if="sourceError" class="small-label">{{ sourceError }}</p>
      <p v-if="run.photoComparisonNote" class="small-label">
        {{ run.photoComparisonNote }}
      </p>
    </section>
    <section
      v-if="run.review && !isRunning(run) && run.status === 'review_ready'"
      class="review-result"
    >
      <span class="eyebrow">REVISIT THE EVIDENCE</span>
      <h3>这次观察，如何改变判断？</h3>
      <ReviewComparison
        v-if="run.review.actionReviews?.length"
        :rows="run.review.actionReviews"
        @cite="emit('cite', $event)"
      />
      <section v-if="run.review.changes?.length">
        <h4>与上次相比，建议为什么变化？</h4>
        <ul>
          <li v-for="change in run.review.changes" :key="change">
            {{ change }}
          </li>
        </ul>
      </section>
      <h4>新增事实与线索</h4>
      <ul>
        <li v-for="s in run.review.facts" :key="s">{{ s }}</li>
      </ul>
      <article
        v-for="(h, i) in run.review.hypotheses"
        :key="i"
        class="hypothesis-review"
        :data-assessment="h.status"
      >
        <span>{{ labels[h.status] || "需核实" }}</span>
        <h4>{{ h.hypothesis }}</h4>
        <p>{{ h.reason }}</p>
        <button
          v-for="id in h.evidenceIds"
          :key="id"
          class="text-link"
          @click="emit('cite', id)"
        >
          {{ id }}
        </button>
      </article>
      <p v-if="!run.review.hypotheses.length" class="small-label">
        上一轮没有结构化假设，本次只复核事实与信息缺口。
      </p>
      <div class="review-next">
        <div>
          <h4>仍需核实</h4>
          <ul>
            <li v-for="s in run.review.missingInfo" :key="s">{{ s }}</li>
          </ul>
        </div>
        <div>
          <h4>下一步观察</h4>
          <ol>
            <li v-for="s in run.review.nextActions" :key="s">{{ s }}</li>
          </ol>
        </div>
      </div>
      <div v-if="run.review.escalation.length" class="review-escalation">
        <b>需要专业人员核实的情况</b>
        <ul>
          <li v-for="s in run.review.escalation" :key="s">{{ s }}</li>
        </ul>
      </div>
      <p v-if="run.review.whenToReview">
        <b>下次复查：</b>{{ run.review.whenToReview }}
      </p>
      <p class="small-label">
        这是基于当前证据的复核建议，不是确诊，也不表示问题已经解决。
      </p>
    </section>
    <button
      v-if="
        run.mode === 'review' && ['failed', 'cancelled'].includes(run.status)
      "
      class="button secondary"
      :disabled="busy || saving"
      @click="retry"
    >
      重试这次复核
    </button>
    <button
      v-if="enabled"
      class="button secondary"
      :disabled="busy || saving"
      :aria-expanded="open"
      @click="open = !open"
    >
      {{ open ? "收起现场记录" : "记录现场情况 / 补拍照片" }}
    </button>
    <form
      v-if="open && enabled"
      ref="inspectionForm"
      class="inspection-form"
      @submit.prevent="submit"
    >
      <h3>把检查结果带回来。</h3>
      <p class="small-label">
        按实际情况填写，未检查可以保留。照片会压缩后保存，仅当前账号可查看，用于历史回看与前后对照。
      </p>
      <label
        >观察时间（最近30天）<input
          v-model="observedAt"
          type="datetime-local"
          required
          :disabled="saving || busy"
      /></label>
      <div class="observation-grid">
        <label
          v-for="[key, label, options] in [
            [
              'symptomPart',
              '症状部位',
              ['未检查', '下部老叶', '上部新叶', '全株', '果实', '其他'],
            ],
            [
              'rootZone',
              '根区情况',
              [
                '未检查',
                '有积水',
                '偏干（用户观察）',
                '湿润（用户观察）',
                '无法判断',
              ],
            ],
            [
              'pestSigns',
              '虫害线索',
              ['未检查', '发现可见线索', '未见可见线索', '无法判断'],
            ],
            [
              'trend',
              '变化情况',
              ['首次记录', '改善', '无明显变化', '加重', '无法判断'],
            ],
          ] as const"
          :key="key"
          >{{ label
          }}<select
            :aria-label="label"
            v-model="observation[key]"
            :disabled="saving || busy"
          >
            <option v-for="option in options" :key="option">
              {{ option }}
            </option>
          </select></label
        >
      </div>
      <fieldset v-for="(c, i) in checks" :key="i" :disabled="saving || busy">
        <legend>{{ i + 1 }}. {{ c.action }}</legend>
        <label
          >检查状态<select aria-label="检查状态" v-model="c.result">
            <option>未检查</option>
            <option>已观察</option>
            <option>无法判断</option>
          </select></label
        ><label
          >该项记录<input
            v-model="c.note"
            maxlength="200"
            placeholder="例如：根区可见积水，尚未测量土壤含水量"
        /></label>
      </fieldset>
      <label
        >现场补充<textarea
          v-model="observation.notes"
          rows="3"
          maxlength="1000"
          :disabled="saving || busy"
          placeholder="写下现场事实、近期变化或需要复核的问题"
        ></textarea>
      </label>
      <div class="inspection-photo-inputs">
        <article v-for="(photo, i) in photos" :key="photo.key">
          <div>
            <label
              >照片角度<select
                aria-label="照片角度"
                v-model="photo.angle"
                :disabled="saving || busy"
              >
                <option
                  v-for="angle in ['整株', '叶片正面', '叶背', '果实', '其他']"
                  :key="angle"
                >
                  {{ angle }}
                </option>
              </select></label
            ><button
              type="button"
              class="text-link"
              :disabled="saving || busy"
              @click="photos.splice(i, 1)"
            >
              移除照片 {{ i + 1 }}
            </button>
          </div>
          <label
            >拍摄时间（用户填写）<input
              type="datetime-local"
              :value="localTime(photo.capturedAt)"
              :disabled="saving || busy"
              required
              @input="
                photo.capturedAt = new Date(
                  ($event.target as HTMLInputElement).value,
                ).getTime()
              " /></label
          ><ImageUpload
            :disabled="saving || busy"
            @change="photo.base64 = $event"
          />
        </article>
      </div>
      <button
        type="button"
        class="button secondary"
        :disabled="saving || busy || photos.length >= 3"
        @click="addPhoto"
      >
        添加补拍照片（{{ photos.length }}/3）
      </button>
      <p class="small-label">
        建议整株、叶片正面与叶背各一张。角度或光线不同，不直接代表病情变化。
      </p>
      <button class="button primary" :disabled="saving || busy">
        {{ saving ? "正在保存现场记录…" : "保存现场记录并让 Agent 复核" }}
      </button>
    </form>
    <p v-if="error" class="error-banner" role="alert">{{ error }}</p>
  </section>
</template>
<style>
.inspection-panel {
  margin: 24px 0;
}
.inspection-panel h3 {
  font: 23px var(--serif);
  margin: 10px 0 18px;
  color: #315c57;
}
.observation-receipt,
.review-result,
.inspection-form {
  padding: 24px;
  border: 1px solid #cbded9;
  background: #f2f8f5;
  border-radius: 12px;
  margin: 16px 0;
}
.observation-receipt > p {
  font-size: 12px;
  line-height: 1.9;
}
.observation-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 14px;
  margin: 18px 0;
}
.observation-grid dt {
  font-size: 11px;
  color: #6b8479;
}
.observation-grid dd {
  margin: 5px 0;
  font-size: 13px;
  color: #365d4d;
}
.observation-notes {
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}
.inspection-check-receipt {
  font-size: 12px;
  line-height: 1.9;
  padding-left: 18px;
}
.inspection-check-receipt small {
  display: block;
  white-space: pre-wrap;
}
.inspection-panel > .button {
  margin: 6px 8px 0 0;
}
.inspection-form label {
  display: grid;
  gap: 6px;
  font-size: 12px;
  min-width: 0;
}
.inspection-form input,
.inspection-form select,
.inspection-form textarea {
  width: 100%;
  min-width: 0;
  box-sizing: border-box;
  border: 1px solid #cad9d0;
  border-radius: 6px;
  padding: 10px;
  background: white;
  color: #36584a;
  font: inherit;
}
.inspection-form fieldset {
  border: 1px solid #d6e2db;
  border-radius: 8px;
  margin: 15px 0;
  padding: 15px;
  display: grid;
  gap: 10px;
  min-width: 0;
}
.inspection-form legend {
  font-size: 12px;
  padding: 0 4px;
}
.inspection-form > .button {
  margin-top: 12px;
}
.inspection-photo-inputs article {
  padding: 16px;
  background: white;
  border: 1px solid #d4dfd8;
  border-radius: 8px;
  margin: 15px 0;
}
.inspection-photo-inputs article > div:first-child {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  align-items: center;
  margin-bottom: 12px;
}
.inspection-photo-inputs .upload {
  margin-top: 12px;
}
.inspection-photo-inputs img.preview {
  max-height: 220px;
}
.photo-comparison {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(220px, 100%), 1fr));
  gap: 16px;
}
.photo-comparison figure {
  margin: 12px 0;
}
.photo-comparison img {
  display: block;
  width: 100%;
  max-height: 280px;
  object-fit: contain;
  background: #e6eeea;
  border-radius: 8px;
}
.photo-comparison figcaption {
  font-size: 10px;
  line-height: 1.8;
  color: #75877b;
}
.review-result {
  background: #f4f6fc;
  border-color: #d8ddee;
}
.review-result h4 {
  font-size: 13px;
  color: #53617f;
}
.review-result ul,
.review-result ol {
  font-size: 12px;
  line-height: 1.9;
  padding-left: 19px;
}
.hypothesis-review {
  background: white;
  padding: 16px;
  border: 1px solid #dbe0eb;
  border-radius: 8px;
  margin: 13px 0;
}
.hypothesis-review > span {
  font-size: 11px;
  background: #e9eef8;
  color: #5a6e99;
  padding: 4px 8px;
  border-radius: 12px;
}
.hypothesis-review[data-assessment="more_supported"] > span {
  background: #f9ecd4;
  color: #9a733b;
}
.hypothesis-review[data-assessment="less_supported"] > span {
  background: #e6f0eb;
  color: #42735a;
}
.hypothesis-review p {
  font-size: 12px;
  line-height: 1.8;
}
.hypothesis-review .text-link {
  font-size: 10px;
  margin-right: 10px;
}
.review-next {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 18px;
}
.review-escalation {
  background: #fff3df;
  border-radius: 8px;
  padding: 16px;
  font-size: 12px;
  color: #8b693a;
}
@media (max-width: 600px) {
  .observation-grid,
  .review-next {
    grid-template-columns: 1fr;
  }
  .observation-receipt,
  .review-result,
  .inspection-form {
    padding: 17px;
  }
  .inspection-panel > .button {
    max-width: 100%;
    white-space: normal;
  }
  .inspection-photo-inputs article > div:first-child {
    flex-wrap: wrap;
  }
}
</style>
