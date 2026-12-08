<script setup lang="ts">
import { computed } from 'vue';
import type { ProductionTaskMovement, ProductionTaskOutput } from '../types';
import { taskReceiptCartons } from '../utils/taskReceiptCartons';

const props = defineProps<{ output: ProductionTaskOutput; movements: ProductionTaskMovement[] }>();
const cartons = computed(() => taskReceiptCartons(props.output, props.movements));
</script>

<template>
  <span class="receipt-cartons"><b>{{ cartons.totalCartons.toLocaleString() }} 箱</b><span v-if="cartons.tailCartons">（含 {{ cartons.tailCartons.toLocaleString() }} 散箱）</span><span v-if="cartons.looseUnits"> · 另有散装 {{ cartons.looseUnits.toLocaleString() }} {{ output.baseUnit }}</span></span>
</template>
