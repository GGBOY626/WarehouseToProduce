<script setup lang="ts">
import type { Packaging } from '../types';
import PackagingBreakdown from './PackagingBreakdown.vue';
defineOptions({ inheritAttrs: false });
withDefaults(defineProps<{
  compact?: boolean;
  compactFullPackingOnly?: boolean;
  productName: string;
  materialCode: string;
  showMaterialCode?: boolean;
  materialCodeLabel?: string;
  showMaterialBatch?: boolean;
  materialBatchLabel?: string;
  showSubBatch?: boolean;
  materialBatch?: string | null;
  subBatch?: string | null;
  baseUnit: string;
  fullCartons: number;
  tailCartons?: number;
  totalCartons?: number;
  totalBoxes?: number | null;
  packaging?: Packaging[];
  looseUnits: number;
  totalQuantity?: number | null;
  unknownItemCount?: number;
  quantityUnknown?: boolean;
}>(), { showMaterialCode: true, materialCodeLabel: '物料编码', showMaterialBatch: true, materialBatchLabel: '批次', showSubBatch: true });
const number = (value: number) => value.toLocaleString('zh-CN');
</script>
<template>
  <div class="material-summary" :class="{compact}">
    <div class="identity">
      <strong class="material-name">{{ productName }}</strong>
      <div v-if="showMaterialCode || (showMaterialBatch && materialBatch?.trim()) || (showSubBatch && subBatch?.trim())" class="material-identifiers">
        <span v-if="showMaterialCode">{{ materialCodeLabel }} <b class="mono">{{ materialCode }}</b></span>
        <span v-if="showSubBatch && subBatch?.trim()">区分批次 <b class="mono">{{ subBatch }}</b></span>
        <span v-if="showMaterialBatch && materialBatch?.trim()">{{ materialBatchLabel }} <b class="mono">{{ materialBatch }}</b></span>
      </div>
    </div>
    <div class="material-quantities">
      <div v-if="compactFullPackingOnly && packaging?.length === 1" class="quantity-total"><b>{{ number(packaging[0].unitsPerCarton ?? 0) }}×{{ number(packaging[0].cartons) }}</b></div>
      <template v-else>
        <div><small>总箱数</small><b>{{ number(totalCartons ?? fullCartons) }} <small>箱</small></b></div>
        <div v-if="totalBoxes != null"><small>总盒数</small><b>{{ number(totalBoxes) }} <small>盒</small></b></div>
        <div class="quantity-total"><small>{{ unknownItemCount ? '已知总数量' : '总数量' }}</small><b>{{ totalQuantity == null ? '未知' : number(totalQuantity) }} <small v-if="totalQuantity != null">{{ baseUnit }}</small></b></div>
      </template>
    </div>
    <div v-if="!compact" class="packing-info">
      <span v-if="tailCartons" class="carton-counts">{{number(fullCartons)}} 满箱 + {{number(tailCartons)}} 尾箱</span>
      <PackagingBreakdown :packaging="packaging || []" :base-unit="baseUnit" />
      <span v-if="looseUnits" class="loose-note">另有散装：{{number(looseUnits)}} {{baseUnit}}</span>
    </div>
    <small v-if="quantityUnknown || unknownItemCount" class="unknown-note">{{ unknownItemCount ? `含 ${unknownItemCount} 项数量不确定` : '数量不确定' }}</small>
  </div>
</template>
<style scoped>
.material-summary{display:grid;grid-template-columns:minmax(0,1fr) auto;gap:6px 20px;align-items:center;min-width:0;width:100%}
.identity{min-width:0}.material-name{display:block;font-size:16px;line-height:1.4;font-weight:760;overflow-wrap:anywhere;color:var(--ink)}
.material-identifiers{display:flex;flex-wrap:wrap;gap:3px 14px;margin-top:4px;font-size:12px;color:var(--muted)}
.material-identifiers span{overflow-wrap:anywhere;min-width:0}.material-identifiers b{color:var(--blue);font-weight:600}
.material-quantities{display:flex;flex-wrap:wrap;gap:8px 16px;font-variant-numeric:tabular-nums}
.packing-info{grid-column:1/-1;display:grid;gap:3px;font-size:12px;color:var(--muted)}.packing-info:empty{display:none}.carton-counts{color:var(--ink)}.loose-note{color:var(--blue)}
.material-quantities div{display:grid;gap:3px;min-width:0}.material-quantities small{color:var(--muted);font-size:11px;font-weight:400}
.material-quantities b{font-size:16px;overflow-wrap:anywhere;line-height:1.35}.quantity-total b{color:var(--blue)}
.unknown-note{grid-column:1/-1;color:var(--orange);font-size:11px}
@media(max-width:560px){.material-summary{grid-template-columns:minmax(0,1fr);gap:8px}.material-quantities{gap:8px}.material-name{font-size:15px}}
.material-summary.compact{grid-template-columns:minmax(0,1fr) auto;gap:6px 12px}.compact .material-name{font-size:14px}.compact .material-quantities{display:flex;gap:12px}.compact .material-quantities div{display:block}.compact .material-quantities div>small{display:none}.compact .material-quantities b{font-size:14px}.compact .material-identifiers{margin-top:3px}@media(max-width:430px){.material-summary.compact{grid-template-columns:minmax(0,1fr)}.compact .material-quantities{justify-content:flex-start}}
</style>
