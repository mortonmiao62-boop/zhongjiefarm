<script setup lang="ts">
import { ref, watch } from "vue";
import wheatExample from "../assets/diagnose/wheat-example.jpeg?inline";
import Icon from "./Icon.vue";
const imageFailed = ref(false);
const props = defineProps<{ attached?: boolean }>();
const expanded = ref(false);
watch(
  () => props.attached,
  (attached) => {
    if (attached) expanded.value = false;
  },
);
defineEmits<{ (e: "example"): void; (e: "back"): void }>();
</script>
<template>
  <section class="photo-guide">
    <header>
      <span><Icon name="camera" :size="18" />拍照问作物</span
      ><button @click="$emit('back')">文字提问 ↗</button>
    </header>
    <details
      :open="expanded"
      @toggle="expanded = ($event.target as HTMLDetailsElement).open"
    >
      <summary>
        <Icon name="camera" :size="18" /><b>拍摄参考</b
        ><span>整株 · 叶背 · 根区</span><Icon name="down" :size="16" />
      </summary>
      <div class="photo-guide-content">
        <figure v-if="!imageFailed">
          <img
            :src="wheatExample"
            alt="小麦拍摄示例：整株、叶片分布与根区土面"
            @error="imageFailed = true"
          />
          <figcaption>小麦拍摄示例 · 不参与本次分析</figcaption>
        </figure>
        <div v-else class="photo-unavailable" role="status">
          <Icon name="camera" :size="28" />
          <p>示例图片暂不可用</p>
          <small>仍可上传自己的作物照片</small
          ><button @click="imageFailed = false">重新加载</button>
        </div>
        <div class="photo-guide-copy">
          <h2>先拍整株，<br />再看细节。</h2>
          <p>自然光下对焦，保留病叶与健康叶；叶背异常时再补近照。</p>
          <div class="photo-guide-tags">
            <span>整株</span><span>叶片正反面</span><span>根区土面</span>
          </div>
          <div class="photo-question-example">
            <small>这样问更清楚</small>
            <p>下部叶片发黄，持续3天，前天浇过水。先检查什么，还需补拍哪里？</p>
            <button @click="$emit('example')">
              使用提问模板 <Icon name="arrow" :size="15" />
            </button>
          </div>
        </div>
      </div>
    </details>
  </section>
</template>
<style scoped>
.photo-guide {
  max-width: 800px;
  margin: 0 auto;
  color: #263f39;
}
.photo-guide header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  margin-bottom: 14px;
}
.photo-guide header span {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  color: #447889;
}
.photo-guide button {
  border: 0;
  background: none;
  cursor: pointer;
  color: #3f7180;
  font: inherit;
  font-size: 12px;
}
.photo-guide-content {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
  gap: 24px;
  align-items: center;
  padding-top: 20px;
}
.photo-guide details {
  border: 1px solid #e0e7df;
  border-radius: 12px;
  background: #f8f9f5;
  padding: 14px 16px;
}
.photo-guide summary {
  display: flex;
  align-items: center;
  gap: 10px;
  cursor: pointer;
  color: #4c7162;
  list-style: none;
}
.photo-guide summary::-webkit-details-marker {
  display: none;
}
.photo-guide summary b {
  font-size: 13px;
  font-weight: 500;
}
.photo-guide summary span {
  margin-left: auto;
  font-size: 12px;
  color: #819186;
}
.photo-guide details[open] summary > svg:last-child {
  transform: rotate(180deg);
}
.photo-guide figure {
  position: relative;
  margin: 0;
  overflow: hidden;
  border-radius: 16px;
  background: #dbe4dd;
}
.photo-unavailable {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 10px;
  min-height: 190px;
  border: 1px dashed #cbdedc;
  border-radius: 16px;
  color: #648178;
  background: #f1f5f1;
}
.photo-unavailable p {
  margin: 0;
  font-size: 13px;
}
.photo-unavailable small {
  font-size: 11px;
}
.photo-guide img {
  display: block;
  width: 100%;
  height: 270px;
  object-fit: cover;
}
.photo-guide figcaption {
  position: absolute;
  inset: auto 0 0;
  padding: 20px 12px 10px;
  background: linear-gradient(transparent, #15382dcc);
  color: #fff;
  font-size: 10px;
}
.photo-guide h2 {
  font-size: 27px;
  line-height: 1.4;
  letter-spacing: -0.03em;
  margin: 0 0 12px;
  font-weight: 600;
}
.photo-guide-copy > p {
  font-size: 12px;
  line-height: 1.8;
  color: #728079;
}
.photo-guide-tags {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
}
.photo-guide-tags span {
  background: #eef5f7;
  color: #547b88;
  border-radius: 5px;
  padding: 4px 7px;
  font-size: 10px;
}
.photo-question-example {
  border-top: 1px solid #e5e9e5;
  margin-top: 16px;
  padding-top: 14px;
}
.photo-question-example small {
  font-size: 10px;
  color: #8a7853;
}
.photo-question-example p {
  font-size: 12px;
  line-height: 1.8;
  margin: 7px 0;
}
.photo-question-example button {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 0;
}
@media (max-width: 600px) {
  .photo-guide-content {
    grid-template-columns: 1fr;
    gap: 16px;
  }
  .photo-guide img {
    height: 180px;
  }
  .photo-guide h2 {
    font-size: 22px;
  }
  .photo-guide h2 br {
    display: none;
  }
}
</style>
