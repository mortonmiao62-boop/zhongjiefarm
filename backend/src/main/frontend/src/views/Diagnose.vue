<script setup lang="ts">
import { ref } from "vue";
import { useRouter } from "vue-router";
import { useAgentDraft } from "../stores/agentDraft";
import { diagnose } from "../api/diagnose";
import { useUserStore } from "../stores/user";
import ImageUpload from "../components/ImageUpload.vue";
import MessageBubble from "../components/MessageBubble.vue";
import Icon from "../components/Icon.vue";
const emit = defineEmits<{ (e: "login"): void }>();
const user = useUserStore();
const router = useRouter(),
  draft = useAgentDraft();
function continueWithAgent() {
  draft.image = image.value;
  router.push({
    path: "/assistant",
    query: {
      q: "请结合这张照片和当前地块分析可能原因，告诉我自己先检查哪里、怎么观察，列出依据与缺失信息，并整理为我的田间观察清单。",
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
  <div class="diagnose-page page-enter">
    <section class="page-heading">
      <div>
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
          <h2><span class="step-number">02</span> 分析结果</h2>
        </div>
        <div v-if="busy" class="diagnosis-empty" role="status">
          <span class="loading-orbit"></span>
          <h3>正在分析…</h3>
        </div>
        <div v-else-if="result" class="diagnosis-result">
          <MessageBubble role="assistant" :content="result" />
          <p class="disclaimer">
            照片分析无法代替实地检查；不确定时，请咨询当地农技人员。
          </p>
        </div>
        <div v-else class="diagnosis-empty">
          <div class="leaf-study">
            <Icon name="leaf" :size="92" /><span class="scan-corner tl"></span
            ><span class="scan-corner tr"></span
            ><span class="scan-corner bl"></span
            ><span class="scan-corner br"></span>
          </div>
          <h3>等待上传照片</h3>
        </div>
      </section>
    </div>
    <div class="diagnose-note">
      <Icon name="book" :size="20" />
      <button class="text-link" @click="continueWithAgent">
        {{ image ? "结合田块问助手" : "问助手" }}
        <Icon name="arrow" :size="16" />
      </button>
    </div>
  </div>
</template>
