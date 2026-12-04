<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from "vue";

const props = withDefaults(defineProps<{ value: number; duration?: number }>(), {
  duration: 700,
});

const display = ref(0);
let frameId = 0;

function animate(to: number) {
  if (frameId) cancelAnimationFrame(frameId);
  const reduced = window.matchMedia?.("(prefers-reduced-motion: reduce)").matches;
  if (reduced || to <= 0) {
    display.value = to;
    return;
  }
  const from = display.value;
  if (from === to) return;
  const started = performance.now();
  const step = (now: number) => {
    const progress = Math.min(1, (now - started) / props.duration);
    const eased = 1 - Math.pow(1 - progress, 3);
    display.value = Math.round(from + (to - from) * eased);
    if (progress < 1) {
      frameId = requestAnimationFrame(step);
    } else {
      frameId = 0;
    }
  };
  frameId = requestAnimationFrame(step);
}

onMounted(() => animate(props.value));
watch(() => props.value, animate);
onBeforeUnmount(() => {
  if (frameId) cancelAnimationFrame(frameId);
});
</script>

<template>
  <span class="count-up">{{ display }}</span>
</template>

<style scoped>
.count-up {
  font-variant-numeric: tabular-nums;
}
</style>
