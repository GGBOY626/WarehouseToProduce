<script setup lang="ts">
import { computed } from 'vue';
import { areaLanes, laneLabels, rackOrder } from '../utils/warehouse';
import type { WarehouseFilters } from '../utils/warehouse';
import type { WarehouseOverview } from '../types/warehouse';
const props=defineProps<{data:WarehouseOverview;filters:WarehouseFilters;loading:boolean}>();
const emit=defineEmits<{select:[id:number,lane?:string];selectLane:[lane:string];clear:[]}>();
const racks=computed(()=>props.data.areas.filter(a=>a.kind==='RACK'&&rackOrder.includes(a.name)).sort((a,b)=>rackOrder.indexOf(a.name)-rackOrder.indexOf(b.name)));
const cells=computed(()=>{
  const map=new Map<string,{count:number;names:Set<string>}>();
  for(const p of props.data.pallets)for(const key of [String(p.areaId),`${p.areaId}/${p.lane}`]){
    const cell=map.get(key)||{count:0,names:new Set<string>()};
    cell.count++;p.items.forEach(i=>cell.names.add(i.productName));map.set(key,cell);
  }
  return map;
});
function aisle(row:string){return props.data.areas.find(a=>a.kind==='AISLE'&&a.rackRow===row)}
function aisleCount(row:string){return props.data.pallets.filter(p=>props.data.areas.some(a=>a.id===p.areaId&&a.kind==='AISLE'&&a.rackRow===row)).length}
function rackTotal(row:string){const ids=new Set(props.data.areas.filter(a=>a.kind==='RACK'?a.name===row:a.kind==='AISLE'&&a.rackRow===row).map(a=>a.id));return props.data.pallets.filter(p=>ids.has(p.areaId)).length}
function count(id:number,lane=''){return cells.value.get(lane?`${id}/${lane}`:String(id))?.count||0}
function heatClass(value:number){return value>=5?'heat-high':value>=3?'heat-medium':value>0?'heat-low':''}
function description(id:number,lane=''){
  const area=props.data.areas.find(a=>a.id===id);
  const cell=cells.value.get(lane?`${id}/${lane}`:String(id));
  const names=cell?[...cell.names]:[];
  return `${area?.name}${area?.kind==='RACK'?' 排':''} ${laneLabels[lane]||'全部位置'} · ${cell?.count||0} 托${names.length?' · '+names.slice(0,3).join('、')+(names.length>3?'等':''): ' · 尚无已录入托盘'}`;
}
</script>

<template>
  <section class="location-board card" aria-labelledby="warehouse-map-title" :aria-busy="loading">
    <header class="board-heading">
      <div><h2 id="warehouse-map-title">货位看板</h2><p>点击排号或层位筛选 · 数字代表托盘数，不是物料件数</p></div>
      <button v-if="filters.areaId||filters.row||filters.lane||filters.kind" class="btn btn-secondary" @click="emit('clear')">取消位置筛选</button>
      <a class="board-link" href="#stock-list-title">{{filters.areaId||filters.row?'查看筛选结果 ↓':'查看托盘列表 ↓'}}</a>
    </header>
      <div class="map-legend"><span><i class="empty-key"/>未录入</span><span><i class="occupied-key"/>有托盘</span><span><i class="selected-key"/>已选位置</span><span class="mobile-scroll-hint">左右滑动查看货架</span></div>
    <p v-if="loading&&!data.areas.length" class="empty" role="status">正在读取货位…</p>
    <div v-else class="rack-scroll" tabindex="0" role="region" aria-label="货架总览，可横向滚动">
      <div class="rack-map" :style="{ '--rack-count': racks.length }">
        <div class="level-key"><span>货架</span><button type="button" :aria-pressed="filters.kind==='RACK'&&!filters.areaId&&filters.lane==='UPPER'" @click="emit('selectLane','UPPER')">上</button><button type="button" :aria-pressed="filters.kind==='RACK'&&!filters.areaId&&filters.lane==='MIDDLE'" @click="emit('selectLane','MIDDLE')">中</button><button type="button" :aria-pressed="filters.kind==='RACK'&&!filters.areaId&&filters.lane==='LOWER'" @click="emit('selectLane','LOWER')">下</button><button type="button" :aria-pressed="filters.kind==='AISLE'&&!filters.areaId" @click="emit('selectLane','AISLE')">过道</button></div>
        <div v-for="rack in racks" :key="rack.id" class="rack-column" :class="{selected:filters.row===rack.name}">
          <button class="rack-letter" :title="description(rack.id)" :aria-label="description(rack.id)" :aria-pressed="filters.areaId===rack.id&&!filters.lane" @click="emit('select',rack.id)"><strong>{{rack.name}}</strong><small>{{rackTotal(rack.name)}} 托</small></button>
          <button v-for="lane in areaLanes(rack)" :key="lane" class="rack-cell" :class="[{occupied:count(rack.id,lane)>0},heatClass(count(rack.id,lane))]" :aria-pressed="filters.areaId===rack.id&&filters.lane===lane" :title="description(rack.id,lane)" :aria-label="description(rack.id,lane)" @click="emit('select',rack.id,lane)">{{count(rack.id,lane)}}</button>
          <button class="rack-cell" :class="[{occupied:aisleCount(rack.name)>0},heatClass(aisleCount(rack.name))]" :disabled="!aisle(rack.name)" :aria-label="rack.name+' 排过道'" :aria-pressed="!!aisle(rack.name)&&filters.areaId===aisle(rack.name)?.id" @click="emit('select',aisle(rack.name)!.id)">{{aisleCount(rack.name)}}</button>
        </div>
      </div>
    </div>
    <p class="map-note">0 表示尚无已录入托盘，不代表已确认空位。</p>
  </section>
</template>

<style scoped>
.location-board{overflow:hidden}.board-heading{display:flex;justify-content:space-between;align-items:center;gap:12px;padding:16px 18px 10px}.board-heading h2{font-size:16px;margin:0}.board-heading p{font-size:12px;color:var(--muted);margin:6px 0 0;line-height:1.6}.board-link{font-size:12px;color:var(--blue);white-space:nowrap;padding:12px 0}.board-heading .btn{font-size:12px;flex-shrink:0}.map-legend{display:flex;align-items:center;flex-wrap:wrap;gap:14px;padding:0 18px 12px;font-size:11px;color:var(--muted)}.map-legend span{display:flex;align-items:center;gap:5px}.map-legend i{width:10px;height:10px;border:1px solid #dce2e5;border-radius:2px}.empty-key{background:#f1f4f5}.occupied-key{background:#d9eaf2!important;border-color:#9bbaca!important}.selected-key{background:var(--blue);border-color:var(--blue)!important}.mobile-scroll-hint{display:none!important}.rack-scroll{position:relative;contain:inline-size;overflow-x:auto;padding:2px 18px 16px;overscroll-behavior-x:contain}.rack-scroll:focus-visible{outline:2px solid var(--blue);outline-offset:-3px}.rack-map{display:grid;width:100%;grid-template-columns:26px repeat(var(--rack-count),minmax(44px,1fr));gap:5px;min-width:710px}.level-key,.rack-column{display:grid;grid-template-rows:36px repeat(4,42px);gap:4px}.level-key{font-size:11px;color:var(--muted);text-align:center;align-items:center}.rack-column{padding:0 3px 5px;border-inline:2px solid #cfdae0;border-bottom:2px solid #cfdae0;border-radius:4px;background:#f8fafb}.rack-column.selected{border-color:var(--blue)}.rack-letter,.rack-cell{position:relative;border:1px solid transparent;border-radius:4px;cursor:pointer}.rack-letter{background:transparent;font-size:14px;font-weight:750;color:var(--blue)}.rack-cell{background:#eef1f3;color:#637078;font:500 16px Consolas,monospace}.rack-cell.occupied{background:#d9eaf2;border-color:#b4cedb;color:var(--blue);font-weight:750}.rack-letter[aria-pressed=true],.rack-cell[aria-pressed=true],.aisle-lanes button[aria-pressed=true]{background:var(--blue);color:white;border-color:var(--blue);box-shadow:inset 0 0 0 1px white}.aisle-detail{padding:8px 18px;border-top:1px solid var(--line)}.aisle-heading{display:flex;align-items:center;justify-content:space-between;gap:12px}.aisle-heading h3{margin:0;font-size:13px;white-space:nowrap}.aisle-picker{display:flex;align-items:center;gap:8px;min-width:0;font-size:12px}.aisle-picker label{white-space:nowrap;color:var(--muted)}.aisle-picker select{max-width:240px;font-size:12px}.aisle-map{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:12px;margin-top:10px}.aisle-strip{min-width:0}.aisle-title{display:flex;align-items:center;justify-content:space-between;gap:8px;width:100%;min-height:40px;padding:0 4px;background:none;border:0;cursor:pointer;text-align:left}.aisle-title strong{font-size:13px;overflow-wrap:anywhere}.aisle-title span{font-size:11px;color:var(--muted);white-space:nowrap}.aisle-title[aria-pressed=true]{color:var(--blue);text-decoration:underline;text-underline-offset:4px}.aisle-lanes{display:flex;gap:6px}.aisle-lanes button{flex:1;display:flex;align-items:center;justify-content:space-between;min-width:0;gap:4px;min-height:44px;border:1px solid #dce2e5;background:#f1f4f5;border-radius:5px;padding:8px;color:#68777e;cursor:pointer;font-size:12px}.aisle-lanes button.occupied{background:#d9eaf2;color:var(--blue);border-color:#b4cedb}.aisle-lanes b{font:700 16px Consolas,monospace}.map-note{margin:0;padding:0 18px 12px;color:var(--muted);font-size:11px;line-height:1.7}.hint{margin:10px 0 0}@media(max-width:760px){.mobile-scroll-hint{display:flex!important;margin-left:auto}.board-heading{align-items:flex-start}.board-heading,.aisle-detail{padding-inline:12px}.map-legend,.rack-scroll{padding-inline:12px}.aisle-map{grid-template-columns:1fr}.aisle-picker label{display:none}}@media(max-width:420px){.board-heading{flex-wrap:wrap}.board-heading .btn,.board-link{min-height:36px;padding:6px 8px}.mobile-scroll-hint{width:100%;margin:0}.aisle-picker{max-width:60%}}
</style>
<style scoped>
.location-board{border-color:#dce5eb;border-radius:12px;box-shadow:0 2px 8px #17364b05}
.board-heading{padding:20px 20px 14px;align-items:center;gap:16px}
.board-heading h2{font-size:16px;color:#263f4e;line-height:1.5}
.board-heading p{font-size:12px;color:#657d8a;line-height:1.7;margin-top:5px}
.board-link{color:#416a82;font-size:12px}
.map-legend{padding:0 20px 16px;gap:16px;font-size:11px;color:#647c8b;line-height:1.5}
.map-legend i{width:11px;height:11px;border-radius:3px}
.rack-scroll{padding:0 20px 18px}
.rack-map{gap:8px;grid-template-columns:32px repeat(var(--rack-count),minmax(44px,1fr))}
.level-key,.rack-column{grid-template-rows:36px repeat(4,44px);gap:6px}
.level-key{font-size:11px;color:#667e8d}
.rack-column{padding:0 4px 6px;border:1px solid #dce5eb;border-radius:7px;background:#fafcfd}
.rack-column.selected{border-color:#7ba5bc}
.rack-letter{font-size:14px;letter-spacing:.02em}
.rack-letter{display:flex;flex-direction:column;align-items:center;justify-content:center;gap:1px;line-height:1.1}
.rack-letter small{font-size:9px;font-weight:500;letter-spacing:0;color:#718694}
.rack-letter:hover:not([aria-pressed=true]),.level-key button:hover:not([aria-pressed=true]){background:#edf3f6}
.level-key button{border:0;border-radius:4px;background:transparent;color:#667e8d;font:inherit;cursor:pointer}
.level-key button:focus-visible{outline:2px solid var(--blue);outline-offset:1px}
.level-key button[aria-pressed=true]{background:var(--blue);color:#fff}
.rack-cell{border:1px solid #edf1f4;background:#f4f7f9;color:#a3b1bb;font-size:15px;font-weight:400;border-radius:5px}
.rack-cell.occupied{background:#e4f0f7;border-color:#bcd4e3;color:#245a78;font-weight:700;font-size:17px}
.rack-cell.heat-low{background:#e6f1f7}.rack-cell.heat-medium{background:#d8eaf3}.rack-cell.heat-high{background:#c8e0ed}
.rack-cell:hover:not(:disabled){border-color:#7ba5bc;box-shadow:inset 0 0 0 1px #7ba5bc}
.rack-cell[aria-pressed=true],.rack-letter[aria-pressed=true]{background:var(--blue);border-color:var(--blue);color:white;box-shadow:inset 0 0 0 1px #ffffffbf}
.rack-cell:disabled{opacity:.5;cursor:default}
.rack-cell:focus-visible,.rack-letter:focus-visible{outline:2px solid var(--blue);outline-offset:2px}
.map-note{padding:0 20px 16px;margin:0;font-size:11px;line-height:1.7;color:#6d8391}
@media(max-width:650px){.board-heading{padding:16px 14px 12px;align-items:flex-start;flex-wrap:wrap}.map-legend{gap:10px 14px;padding-inline:14px}.rack-scroll{padding-inline:14px}.map-note{padding-inline:14px}.rack-map{gap:6px}}
</style>
