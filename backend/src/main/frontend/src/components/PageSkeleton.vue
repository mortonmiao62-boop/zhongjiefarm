<script setup lang="ts">
withDefaults(defineProps<{ kind?: string }>(), { kind: "overview" });
</script>
<template>
  <div
    class="page-skeleton"
    :data-kind="kind"
    role="status"
    aria-label="正在加载内容"
    aria-busy="true"
  >
    <template v-if="kind === 'scene'"
      ><div class="skeleton-field-map"><i v-for="n in 4" :key="n"></i></div
    ></template>
    <template v-else-if="kind === 'analysis'"
      ><i class="skeleton-line short"></i
      ><i
        v-for="n in 4"
        :key="n"
        class="skeleton-line"
        :class="{ short: n === 4 }"
      ></i
    ></template>
    <template v-else-if="kind === 'form' || kind === 'conditions'"
      ><div class="skeleton-form">
        <div v-for="n in 6" :key="n">
          <i class="skeleton-line short"></i><i class="skeleton-input"></i>
        </div>
      </div>
      <i class="skeleton-input skeleton-submit"></i
    ></template>
    <template v-else
      ><i class="skeleton-line skeleton-title"></i>
      <div class="skeleton-columns">
        <div class="skeleton-main">
          <div v-if="kind === 'overview'" class="skeleton-field-map">
            <i v-for="n in 4" :key="n"></i>
          </div>
          <i v-else-if="kind === 'diagnose'" class="skeleton-photo"></i
          ><template v-else
            ><i class="skeleton-line short"></i
            ><i v-for="n in 5" :key="n" class="skeleton-line"></i
            ><i class="skeleton-input"></i
          ></template>
        </div>
        <aside>
          <i class="skeleton-line short"></i
          ><i v-for="n in 4" :key="n" class="skeleton-line"></i
          ><i class="skeleton-input"></i>
        </aside></div
    ></template>
  </div>
</template>
