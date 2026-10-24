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
        <span class="eyebrow">A CLOSER LOOK</span>
        <h1>从一片叶子，读懂生长。</h1>
        <p>带上你的作物照片，一起看看那些不寻常的变化。</p>
      </div>
      <span class="outlined-label"
        ><Icon name="camera" :size="16" />作物诊室</span
      >
    </section>
    <div class="diagnose-grid">
      <section class="upload-panel">
        <div class="panel-heading">
          <h2><span class="step-number">01</span> 看看作物的样子</h2>
          <span class="small-label">PHOTO</span>
        </div>
        <ImageUpload :disabled="busy" @change="onImage" />
        <div class="photo-tips">
          <h3>一张好照片，能说明更多。</h3>
          <p>
            自然光下对准异常叶片，保持清晰。建议同时观察叶背和整株状态，避免滤镜与过度曝光。
          </p>
        </div>
        <button
          class="button primary diagnose-run"
          :disabled="!image || busy"
          @click="run"
        >
          <Icon :name="busy ? 'clock' : 'spark'" :size="18" />{{
            busy
              ? "正在观察作物，请稍候…"
              : user.farmer
                ? "分析这张照片"
                : "登录并分析照片"
          }}<Icon v-if="!busy" name="arrow" :size="18" />
        </button>
        <p v-if="error" class="error-banner" role="alert">
          {{ error }}，可以再次尝试。
        </p>
      </section>
      <section class="diagnosis-panel">
        <div class="panel-heading">
          <h2><span class="step-number">02</span> 留意这些信号</h2>
          <span class="small-label">OBSERVATIONS</span>
        </div>
        <div v-if="busy" class="diagnosis-empty" role="status">
          <span class="loading-orbit"></span>
          <h3>正在观察叶片与植株特征</h3>
          <p>分析完成后，会在这里展示症状判断与建议。</p>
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
          <span class="eyebrow">EVERY LEAF TELLS A STORY</span>
          <h3>答案，藏在细节里。</h3>
          <p>
            上传一张照片后，助手会帮你梳理<br />可见症状、可能原因和下一步观察建议。
          </p>
          <div class="observation-tags">
            <span>症状观察</span><span>原因分析</span><span>处理建议</span>
          </div>
        </div>
      </section>
    </div>
    <div class="diagnose-note">
      <Icon name="book" :size="20" />
      <div>
        <b>照片只是线索，田里的情况同样重要。</b>
        <p>
          诊断后，可以回到农事助手，补充作物生长阶段、最近的施肥和浇水情况。
        </p>
      </div>
      <button class="text-link" @click="continueWithAgent">
        {{ image ? "带上照片，结合地块分析" : "找助手聊聊" }}
        <Icon name="arrow" :size="16" />
      </button>
    </div>
  </div>
</template>
