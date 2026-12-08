<script setup lang="ts">
import { computed } from 'vue';
import type { ProductionTask } from '../types';
import { showDateTime } from '../utils/time';
import TaskReceiptCartons from './TaskReceiptCartons.vue';
import { completedTaskPrimaryMaterial, completedTaskProductionPercent, completedTaskTime, completedTaskTimeLabel } from '../utils/completedTaskList';

const props = defineProps<{ task: ProductionTask }>();
const completedAt = computed(() => completedTaskTime(props.task));
const completedAtLabel = computed(() => {
  const value = completedTaskTimeLabel(props.task);
  return value.includes('T') ? showDateTime(value) : value || '时间待补';
});
const primaryMaterial = computed(() => completedTaskPrimaryMaterial(props.task));
const productionPercent = computed(() => completedTaskProductionPercent(props.task));
</script>

<template>
  <RouterLink class="completed-task-row" :to="`/production-tasks/${task.id}`" :aria-label="`${task.name}，完成时间 ${completedAtLabel}，查看任务详情`">
    <span class="completed-task-heading">
      <strong class="completed-task-name">{{ task.name }}</strong>
      <time v-if="completedAt" class="completed-task-time" :datetime="completedAt">{{ completedAtLabel }}</time>
      <span v-else class="completed-task-time">{{ completedAtLabel }}</span>
    </span>
    <span class="completed-task-details">
      <span class="completed-task-progress"><span>完成度</span><strong>{{ productionPercent == null ? '—' : `${productionPercent}%` }}</strong></span>
      <span class="completed-task-material">
        <span>主料净用量</span>
        <strong v-if="primaryMaterial">{{ primaryMaterial.name }} · {{ primaryMaterial.quantity == null ? '待确认' : primaryMaterial.quantity.toLocaleString() }}{{ primaryMaterial.unit ? ` ${primaryMaterial.unit}` : '' }}</strong>
        <strong v-else>暂无主料数据</strong>
      </span>
    </span>
    <span v-if="task.output" class="completed-task-receipt"><span>累计回仓</span><TaskReceiptCartons :output="task.output" :movements="task.movements" /></span>
  </RouterLink>
</template>

<style scoped>
.completed-task-row{display:grid;gap:9px;min-width:0;padding:14px 16px;background:var(--panel);border:1px solid var(--line);border-radius:var(--radius);transition:border-color .14s,box-shadow .14s}
.completed-task-row:hover{border-color:#b9c5ca;box-shadow:0 2px 8px rgba(20,39,50,.06)}
.completed-task-row:focus-visible{outline:3px solid rgba(31,107,138,.35);outline-offset:2px}
.completed-task-heading{display:flex;align-items:flex-start;justify-content:space-between;gap:16px;min-width:0}
.completed-task-name{min-width:0;font-size:15px;line-height:1.5;font-weight:700;overflow-wrap:anywhere}
.completed-task-time{flex:none;padding-top:1px;color:var(--blue);font-size:13px;font-weight:750;font-variant-numeric:tabular-nums;white-space:nowrap}
.completed-task-details{display:flex;justify-content:space-between;align-items:baseline;gap:16px;min-width:0;color:var(--muted);font-size:12px;line-height:1.5}
.completed-task-progress,.completed-task-material{display:flex;align-items:baseline;gap:7px;min-width:0}
.completed-task-progress strong{color:var(--green);font-size:15px;font-variant-numeric:tabular-nums}
.completed-task-material{justify-content:flex-end;text-align:right}
.completed-task-material strong{color:var(--ink);font-size:13px;font-weight:600;overflow-wrap:anywhere}
.completed-task-receipt{display:flex;align-items:baseline;flex-wrap:wrap;gap:7px;color:var(--muted);font-size:12px;line-height:1.5}.completed-task-receipt :deep(b){color:var(--ink);font-size:14px;font-variant-numeric:tabular-nums}
@media(max-width:520px){.completed-task-row{gap:7px;padding:12px}.completed-task-heading{gap:9px}.completed-task-name{font-size:14px}.completed-task-time{font-size:12px}.completed-task-details{align-items:flex-start;flex-direction:column;gap:3px}.completed-task-progress,.completed-task-material{flex-wrap:wrap;justify-content:flex-start;text-align:left}.completed-task-progress strong{font-size:14px}}
</style>
