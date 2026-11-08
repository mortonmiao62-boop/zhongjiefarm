<script setup lang="ts">
import { ref, watch } from "vue";
const props = defineProps<{ src: string }>();
const failed = ref(false);
const viewer = ref<HTMLDialogElement>();
watch(
  () => props.src,
  () => {
    failed.value = false;
  },
);
</script>
<template>
  <figure class="record-photo">
    <button
      v-if="!failed"
      type="button"
      class="photo-thumbnail"
      aria-label="放大农事照片"
      @click="viewer?.showModal()"
    >
      <img
        v-if="!failed"
        :src="src"
        alt="本次农事记录照片"
        loading="lazy"
        @error="failed = true"
      />
      <span>查看照片 ↗</span>
    </button>
    <figcaption v-else>原图暂不可用，请重新上传</figcaption>
    <dialog
      ref="viewer"
      class="photo-viewer"
      aria-label="农事照片"
      @click="if ($event.target === viewer) viewer?.close();"
    >
      <button
        type="button"
        class="photo-close"
        autofocus
        @click="viewer?.close()"
      >
        关闭 ×
      </button>
      <img :src="src" alt="农事记录原图" />
    </dialog>
  </figure>
</template>
<style scoped>
.photo-thumbnail {
  padding: 0;
  border: 1px solid #deded3;
  border-radius: 12px;
  overflow: hidden;
  background: #f2f0e9;
  cursor: zoom-in;
}
.photo-thumbnail span {
  display: block;
  padding: 7px 10px;
  font-size: 11px;
  color: #566b63;
  text-align: left;
}
.record-photo .photo-thumbnail img {
  width: 150px;
  height: 100px;
  object-fit: cover;
  border-radius: 0;
}
.photo-viewer {
  padding: 46px 12px 12px;
  border: 0;
  border-radius: 16px;
  background: #fffdf8;
  max-width: 90vw;
  max-height: 90vh;
}
.photo-viewer::backdrop {
  background: #10271fbd;
}
.record-photo .photo-viewer img {
  width: auto;
  max-width: 85vw;
  max-height: 75vh;
  object-fit: contain;
}
.photo-close {
  position: absolute;
  right: 12px;
  top: 10px;
  padding: 5px 10px;
  border: 1px solid #deded3;
  background: white;
  border-radius: 7px;
  cursor: pointer;
}
.record-photo {
  margin: 10px 0;
}
.record-photo img {
  display: block;
  max-width: 100%;
  width: 260px;
  max-height: 200px;
  object-fit: contain;
  object-position: left;
  border-radius: 10px;
}
.record-photo figcaption {
  padding: 12px;
  color: #8d8170;
  font-size: 12px;
  background: #f5f1e8;
  border-radius: 8px;
}
</style>
