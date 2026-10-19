<script setup lang="ts">
import { ref } from "vue";
import Icon from "./Icon.vue";
const props = withDefaults(defineProps<{ disabled?: boolean }>(), {
  disabled: false,
});
const emit = defineEmits<{ (e: "change", base64: string): void }>();
const preview = ref(""),
  error = ref(""),
  processing = ref(false),
  dragging = ref(false);
const inputRef = ref<HTMLInputElement | null>(null);
function pick() {
  if (!props.disabled && !processing.value) inputRef.value?.click();
}
function onFile(e: Event) {
  const file = (e.target as HTMLInputElement).files?.[0];
  if (file) readAndCompress(file);
}
function onDrop(e: DragEvent) {
  dragging.value = false;
  const file = e.dataTransfer?.files?.[0];
  if (file) readAndCompress(file);
}
function onPaste(e: ClipboardEvent) {
  const item = Array.from(e.clipboardData?.items || []).find((item) =>
    item.type.startsWith("image/"),
  );
  const file = item?.getAsFile();
  if (file) {
    e.preventDefault();
    readAndCompress(file);
  }
}
async function readAndCompress(file: File) {
  if (props.disabled || processing.value) return;
  error.value = "";
  if (!["image/jpeg", "image/png", "image/webp"].includes(file.type)) {
    error.value = "请选择 JPG、PNG 或 WebP 图片。";
    return;
  }
  if (file.size > 10 * 1024 * 1024) {
    error.value = "图片超过 10 MB，请选择小一些的照片。";
    return;
  }
  processing.value = true;
  try {
    const data = await compressImage(file);
    preview.value = data;
    emit("change", data);
  } catch {
    error.value = "这张图片无法读取，请换一张照片。";
  } finally {
    processing.value = false;
    if (inputRef.value) inputRef.value.value = "";
  }
}
function compressImage(file: File): Promise<string> {
  return new Promise((resolve, reject) => {
    const img = new Image(),
      url = URL.createObjectURL(file);
    img.onload = () => {
      try {
        const scale = Math.min(1, 1024 / Math.max(img.width, img.height));
        const canvas = document.createElement("canvas");
        canvas.width = Math.max(1, Math.round(img.width * scale));
        canvas.height = Math.max(1, Math.round(img.height * scale));
        const ctx = canvas.getContext("2d");
        if (!ctx) throw new Error("Canvas unavailable");
        ctx.fillStyle = "#ffffff";
        ctx.fillRect(0, 0, canvas.width, canvas.height);
        ctx.drawImage(img, 0, 0, canvas.width, canvas.height);
        resolve(canvas.toDataURL("image/jpeg", 0.82));
      } catch (e) {
        reject(e);
      } finally {
        URL.revokeObjectURL(url);
      }
    };
    img.onerror = () => {
      URL.revokeObjectURL(url);
      reject(new Error("Invalid image"));
    };
    img.src = url;
  });
}
</script>
<template>
  <div
    class="upload"
    :class="{ dragging }"
    tabindex="0"
    role="group"
    aria-label="上传作物照片，支持拖放和粘贴"
    :aria-busy="processing"
    @keydown.enter.self="pick"
    @keydown.space.self.prevent="pick"
    @dragover.prevent="dragging = !disabled"
    @dragleave="dragging = false"
    @drop.prevent="onDrop"
    @paste="onPaste"
  >
    <input
      ref="inputRef"
      type="file"
      accept="image/jpeg,image/png,image/webp"
      class="hidden"
      aria-label="选择作物照片"
      :disabled="disabled || processing"
      @change="onFile"
    />
    <template v-if="preview"
      ><img :src="preview" class="preview" alt="待分析的作物照片" /><button
        type="button"
        class="re-pick"
        :disabled="disabled || processing"
        @click="pick"
      >
        换一张照片
      </button></template
    >
    <template v-else
      ><div class="hint">
        <div class="ico"><Icon name="upload" :size="34" /></div>
        <p>把作物照片拖到这里<br />也可以点击下方按钮选择</p>
      </div>
      <button
        type="button"
        class="pick"
        :disabled="disabled || processing"
        @click="pick"
      >
        {{ processing ? "正在读取…" : "选择一张照片" }}</button
      ><span class="small-label">JPG / PNG / WebP · 最大 10 MB</span></template
    >
    <p v-if="error" class="error" role="alert">{{ error }}</p>
  </div>
</template>
