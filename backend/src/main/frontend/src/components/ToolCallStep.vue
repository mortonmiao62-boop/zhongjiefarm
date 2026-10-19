<script setup lang="ts">
import type { ToolStep } from "../api/agent";
import Icon from "./Icon.vue";

defineProps<{ step: ToolStep }>();

const label: Record<string, string> = {
  list_my_plots: "查询我的地块",
  get_plot_env: "获取地块环境数据",
  get_my_warnings: "查询预警记录",
  get_unhandled_warning_count: "统计未处理预警",
  get_crop_info: "查询作物百科",
  generate_planting_plan: "生成种植方案",
  create_service_order: "提交农事工单",
  list_my_orders: "查询工单列表",
};
</script>

<template>
  <div class="tool-step" :class="step.ok ? 'ok' : 'fail'">
    <span class="dot"
      ><Icon :name="step.ok ? 'check' : 'alert'" :size="13"
    /></span>
    <span class="label">{{ label[step.name] || step.name }}</span>
    <span v-if="!step.ok" class="err">{{ step.summary }}</span>
  </div>
</template>
