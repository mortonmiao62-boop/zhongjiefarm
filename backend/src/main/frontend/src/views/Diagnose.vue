<script setup lang="ts">
import { ref } from "vue";
import { useRouter } from "vue-router";
import { useAgentDraft } from "../stores/agentDraft";
import { diagnose } from "../api/diagnose";
import { useUserStore } from "../stores/user";
import ImageUpload from "../components/ImageUpload.vue";
import MessageBubble from "../components/MessageBubble.vue";
import Icon from "../components/Icon.vue";
import PageSkeleton from "../components/PageSkeleton.vue";
import wheatExample from "../assets/diagnose/wheat-example.jpeg";
const emit = defineEmits<{ (e: "login"): void }>();
const user = useUserStore();
const router = useRouter(),
  draft = useAgentDraft();
function continueWithAgent() {
  draft.image = image.value;
  router.push({
    path: "/assistant",
    query: {
      q: image.value
        ? "请结合这张照片和当前地块分析可能原因，告诉我自己先检查哪里、怎么观察，列出依据与缺失信息，并整理为我的田间观察清单。"
        : "我想咨询作物长势，请先询问我的作物、地区和异常情况。",
    },
  });
}
function useQuestionExample() {
  draft.image = image.value;
  void router.push({
    path: "/assistant",
    query: {
      q: "作物：____；地区：____；生育期：____；异常部位及持续时间：____；近期浇水或施肥：____。请告诉我应先观察什么、还需要补拍哪些照片。",
    },
  });
}
const image = ref(""),
  result = ref(""),
  busy = ref(false),
  error = ref("");
function onImage(base64: string) {
  image.value = base64;
  result.value = "";
  error.value = "";
}
async function run() {
  if (!image.value || busy.value) return;
  if (!user.farmer) {
    emit("login");
    return;
  }
  busy.value = true;
  error.value = "";
  result.value = "";
  try {
    result.value = await diagnose(image.value);
  } catch (e) {
    error.value = (e as Error).message;
  } finally {
    busy.value = false;
  }
}
</script>
<template>
  <div class="diagnose-page studio-diagnose page-enter">
    <section class="page-heading">
      <div class="studio-title">
        <span class="studio-camera"><Icon name="camera" :size="24" /></span>
        <h1>拍照问诊</h1>
      </div>
    </section>
    <div class="diagnose-grid">
      <section class="upload-panel">
        <div class="panel-heading">
          <h2><span class="step-number">01</span> 上传照片</h2>
        </div>
        <ImageUpload :disabled="busy" @change="onImage" />
        <div class="photo-tips">
          <p>拍清异常部位，避免滤镜和过曝。</p>
        </div>
        <button
          class="button primary diagnose-run"
          :disabled="!image || busy"
          @click="run"
        >
          <Icon :name="busy ? 'clock' : 'spark'" :size="18" />{{
            busy ? "分析中…" : user.farmer ? "分析这张照片" : "登录并分析照片"
          }}<Icon v-if="!busy" name="arrow" :size="18" />
        </button>
        <p v-if="error" class="error-banner" role="alert">
          {{ error }}，可以再次尝试。
        </p>
      </section>
      <section class="diagnosis-panel">
        <div class="panel-heading">
          <h2>
            <span class="step-number">02</span>
            {{ result || busy ? "分析结果" : "拍摄示例" }}
          </h2>
        </div>
        <div v-if="busy" class="diagnosis-empty" role="status">
          <h3>正在分析…</h3>
          <PageSkeleton kind="analysis" />
        </div>
        <div v-else-if="result" class="diagnosis-result">
          <MessageBubble role="assistant" :content="result" />
          <p class="disclaimer">
            照片分析无法代替实地检查；不确定时，请咨询当地农技人员。
          </p>
        </div>
        <div v-else class="diagnosis-empty">
          <figure class="photo-example">
            <span class="example-shot"
              ><Icon name="camera" :size="14" /> 整株视角</span
            >
            <span class="example-viewfinder" aria-hidden="true"></span>
            <img
              :src="wheatExample"
              alt="小麦整株与根区拍摄示例，可看到叶片分布及土面"
            />
            <figcaption>拍摄示例 · 非本次上传</figcaption>
          </figure>
          <h3>先拍整株，再补叶片近照</h3>
          <div class="photo-example-tags">
            <span>自然光</span><span>清晰对焦</span><span>补拍叶背</span>
          </div>
          <details class="question-example">
            <summary>怎么提问？</summary>
            <p>
              示例：小麦下部叶片发黄，持续3天，前天浇过水。还需要观察什么、补拍哪里？
            </p>
            <small>同时补充地区和生育期。</small>
          </details>
          <button class="text-link" @click="useQuestionExample">
            按模板提问 ↗
          </button>
        </div>
      </section>
    </div>
    <div v-if="image || result" class="diagnose-note">
      <Icon name="book" :size="20" />
      <button class="text-link" @click="continueWithAgent">
        {{ image ? "结合田块问助手" : "问助手" }}
        <Icon name="arrow" :size="16" />
      </button>
    </div>
  </div>
</template>

<style scoped>
.photo-example {
  margin: 0 0 16px;
  width: 100%;
  max-width: 380px;
  position: relative;
}
.photo-example img {
  display: block;
  width: 100%;
  aspect-ratio: 4/3;
  object-fit: cover;
  border-radius: 12px;
}
.photo-example figcaption {
  position: absolute;
  bottom: 10px;
  left: 10px;
  font-size: 11px;
  color: white;
  background: #244b3edb;
  border-radius: 6px;
  padding: 5px 8px;
}
.diagnosis-empty:has(.photo-example) {
  padding: 24px;
  justify-content: flex-start;
  gap: 12px;
}
.photo-example-tags {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  justify-content: center;
}
.photo-example-tags span {
  font-size: 12px;
  background: #e9f0e4;
  color: #4c684b;
  border-radius: 20px;
  padding: 6px 10px;
}
.question-example {
  width: 100%;
  max-width: 380px;
  text-align: left;
  font-size: 13px;
  line-height: 1.7;
}
.question-example summary {
  cursor: pointer;
  color: #315c46;
}
.question-example p {
  margin: 10px 0;
}
.question-example small {
  color: #76816f;
}
</style>
