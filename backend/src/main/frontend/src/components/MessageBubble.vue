<script setup lang="ts">
import { computed } from "vue";
import { marked } from "marked";
import DOMPurify from "dompurify";
import Icon from "./Icon.vue";

const props = defineProps<{ role: "user" | "assistant"; content: string }>();

const html = computed(() =>
  DOMPurify.sanitize(
    marked.parse(props.content ?? "", { breaks: true }) as string,
    {
      USE_PROFILES: { html: true },
      FORBID_TAGS: ["img", "style", "form", "input", "button"],
      FORBID_ATTR: ["style"],
    },
  ),
);
</script>

<template>
  <div class="msg" :class="role">
    <div class="avatar">
      <Icon :name="role === 'user' ? 'user' : 'spark'" :size="16" />
    </div>
    <div class="bubble">
      <div v-if="role === 'assistant'" class="md" v-html="html"></div>
      <div v-else class="text">{{ content }}</div>
    </div>
  </div>
</template>
