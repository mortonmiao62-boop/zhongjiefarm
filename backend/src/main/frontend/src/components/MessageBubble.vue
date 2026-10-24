<script setup lang="ts">
import { computed } from "vue";
import { marked } from "marked";
import DOMPurify from "dompurify";
import Icon from "./Icon.vue";

const props = defineProps<{
  role: "user" | "assistant";
  content: string;
  citations?: string[];
  citationPrefix?: string;
}>();
const emit = defineEmits<{ (e: "cite", id: string): void }>();
function cite(event: MouseEvent) {
  const link = (event.target as HTMLElement).closest<HTMLAnchorElement>(
    "a[data-evidence]",
  );
  const id = link?.dataset.evidence;
  if (id && props.citations?.includes(id)) {
    event.preventDefault();
    emit("cite", id);
  }
}

const html = computed(() =>
  DOMPurify.sanitize(
    (marked.parse(props.content ?? "", { breaks: true }) as string).replace(
      /\[((?:TOMATO|WHEAT|CORN)-\d+|RAG-[a-f0-9]{16}|FIELD|ENV|PHOTO|CONDITIONS|CATALOG|OBSERVATION|HISTORY)\]/g,
      (original, id: string) =>
        props.citations?.includes(id)
          ? `<a href="#evidence-${props.citationPrefix}-${id}" data-evidence="${id}" class="citation-link">[${id}]</a>`
          : original,
    ),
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
      <div
        v-if="role === 'assistant'"
        class="md"
        @click="cite"
        v-html="html"
      ></div>
      <div v-else class="text">{{ content }}</div>
    </div>
  </div>
</template>
