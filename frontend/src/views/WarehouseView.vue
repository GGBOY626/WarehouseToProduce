<script setup lang="ts">
import { computed, nextTick, onMounted, ref } from 'vue';
import { productsApi } from '../api';
import { warehouseApi } from '../api/warehouse';
import { errorMessage } from '../api/http';
import { areaLanes, laneLabels, rackOrder, emptyWarehouseFilters, filterWarehousePallets, sortWarehousePallets, changeWarehouseScope, searchWarehouse, selectWarehouseBoardLocation } from '../utils/warehouse';
import { showDateTime } from '../utils/time';
import type { Product } from '../types';
import type { WarehousePallet, WarehouseOverview } from '../types/warehouse';
import WarehousePalletForm from '../components/WarehousePalletForm.vue';
import WarehouseLocationBoard from '../components/WarehouseLocationBoard.vue';
import WarehousePalletCard from '../components/WarehousePalletCard.vue';
import WarehouseMaterialSummary from '../components/WarehouseMaterialSummary.vue';
import { summarizeWarehouse } from '../utils/warehouseSummary';
import { preparePhoto } from '../utils/photo';
import AiAssistant from '../components/AiAssistant.vue';
import { useRoute, useRouter } from 'vue-router';
import { watch } from 'vue';
const route=useRoute(),router=useRouter();
const data=ref<WarehouseOverview>({areas:[],pallets:[]}),products=ref<Product[]>([]),loading=ref(true),busy=ref(false),message=ref(''),notice=ref('');
const filters=ref(emptyWarehouseFilters()),loaded=ref(false);
const areaId=computed(()=>filters.value.areaId),lane=computed({get:()=>filters.value.lane,set:value=>filters.value.lane=value});
const rackData=computed<WarehouseOverview>(()=>{const areas=data.value.areas.filter(a=>(a.kind==='RACK'&&rackOrder.includes(a.name))||(a.kind==='AISLE'&&rackOrder.includes(a.rackRow||''))).sort((a,b)=>rackOrder.indexOf(a.rackRow||a.name)-rackOrder.indexOf(b.rackRow||b.name)||a.kind.localeCompare(b.kind));const ids=new Set(areas.map(a=>a.id));return {areas,pallets:data.value.pallets.filter(p=>ids.has(p.areaId))}});
const selectedArea=computed(()=>rackData.value.areas.find(a=>a.id===areaId.value));
const racks=computed(()=>rackData.value.areas.filter(a=>a.kind==='RACK'));
const orderedAreas=computed(()=>rackData.value.areas);
const visible=computed(()=>sortWarehousePallets(filterWarehousePallets(rackData.value.pallets,rackData.value.areas,filters.value),rackData.value.areas));
const palletsByLane=computed(()=>Object.fromEntries(['UPPER','MIDDLE','LOWER','AISLE'].map(lane=>[lane,visible.value.filter(p=>lane==='AISLE'?p.kind==='AISLE':p.kind==='RACK'&&p.lane===lane)])) as Record<string,WarehousePallet[]>);
const viewMode=ref<'pallet'|'material'>('pallet');
const materials=computed(()=>summarizeWarehouse(rackData.value.pallets,rackData.value.areas,filters.value));
const detailDialog=ref<HTMLDialogElement>(),detailPallet=ref<WarehousePallet>();
async function openDetail(p:WarehousePallet){detailPallet.value=rackData.value.pallets.find(row=>row.id===p.id)??p;await nextTick();detailDialog.value?.showModal()}
const hasFilters=computed(()=>Boolean(filters.value.query||filters.value.row||areaId.value||filters.value.finished!==undefined));
const hasScopeFilters=computed(()=>Boolean(filters.value.row||areaId.value||filters.value.lane||filters.value.kind||filters.value.finished!==undefined));
const boardFilterLabel=computed(()=>{
  const area=selectedArea.value;
  if(area)return `${area.kind==='RACK'?area.name:area.rackRow||area.name}${lane.value?` - ${laneLabels[lane.value]}`:area.kind==='AISLE'?' - 过道':''}`;
  if(filters.value.lane)return laneLabels[filters.value.lane]||filters.value.lane;
  if(filters.value.kind==='AISLE')return '过道';
  return filters.value.row?`${filters.value.row} 排`:'';
});
function selectArea(id?:number,l=''){const area=rackData.value.areas.find(a=>a.id===id);if(area)filters.value=selectWarehouseBoardLocation(area,l);else clearLocation()}
function search(query:string){filters.value=searchWarehouse(filters.value,query)}
function selectBoardLane(value:string){filters.value={...filters.value,areaId:undefined,row:'',kind:value==='AISLE'?'AISLE':'RACK',lane:value==='AISLE'?'':value}}
function clearLocation(){filters.value={...filters.value,areaId:undefined,row:'',kind:'',lane:''}}
function clearFilters(){filters.value=emptyWarehouseFilters()}
function changeScope(scope:Parameters<typeof changeWarehouseScope>[1]){filters.value=changeWarehouseScope(filters.value,scope)}
async function load(){
  loading.value=true;message.value='';
  try{
    data.value=await warehouseApi.overview();loaded.value=true;
    if(areaId.value){
      const area=rackData.value.areas.find(a=>a.id===areaId.value);
      if(area)filters.value={...filters.value,lane:areaLanes(area).includes(lane.value)?lane.value:''};
      else clearLocation();
    }
  }catch(e){message.value=errorMessage(e)}finally{loading.value=false}
}

const formDialog=ref<HTMLDialogElement>(),formKey=ref(0),editing=ref<WarehousePallet>(),appendMode=ref(false),duplicateMode=ref(false),initialArea=ref<number>(),initialLane=ref('LOWER');
async function openForm(pallet?:WarehousePallet,append=false,duplicate=false){
  if(pallet)pallet=rackData.value.pallets.find(row=>row.id===pallet!.id)??pallet;
  if(busy.value)return;busy.value=true;message.value='';
  try{products.value=await productsApi.search('',true)}catch{products.value=[];notice.value='已有产品列表暂时无法读取，仍可手动填写产品名称。'}
  editing.value=pallet;appendMode.value=append;duplicateMode.value=duplicate;initialArea.value=pallet?.areaId||areaId.value||racks.value[0]?.id;initialLane.value=pallet?.lane||lane.value||'LOWER';formKey.value++;await nextTick();formDialog.value?.showModal();busy.value=false;
}
async function saved(pallet:WarehousePallet,continueEntry=false){
  const index=data.value.pallets.findIndex(p=>p.id===pallet.id);if(index<0)data.value.pallets.push(pallet);else data.value.pallets[index]=pallet;
  notice.value=`已保存 · ${pallet.location}`;if(!continueEntry)formDialog.value?.close();
}
async function addPalletPhotos(pallet:WarehousePallet,files:File[]){
  if(busy.value||!files.length)return;
  const remaining=Math.max(0,10-(pallet.photos?.length||0));
  if(remaining===0){message.value='每个托盘最多添加 10 张照片。';return}
  busy.value=true;message.value='';
  const accepted=files.slice(0,remaining);
  try{
    for(const file of accepted){
      const prepared=await preparePhoto(file);
      const updated=await warehouseApi.addPalletPhoto(pallet.id,prepared);
      const index=data.value.pallets.findIndex(row=>row.id===updated.id);
      if(index>=0)data.value.pallets[index]=updated;
      if(detailPallet.value?.id===updated.id)detailPallet.value=updated;
      pallet=updated;
    }
    notice.value=`已添加 ${accepted.length} 张托盘照片 · ${pallet.location}`;
    if(files.length>accepted.length)message.value='托盘最多保留 10 张照片，超出部分未上传。';
  }catch(e){message.value=errorMessage(e)}finally{busy.value=false}
}
async function deletePalletPhoto(pallet:WarehousePallet,photoId:number){
  if(busy.value||!window.confirm('从这个托盘移除这张照片？历史记录中的照片仍可查看。'))return;
  busy.value=true;message.value='';
  try{
    const updated=await warehouseApi.removePalletPhoto(pallet.id,photoId);
    const index=data.value.pallets.findIndex(row=>row.id===updated.id);
    if(index>=0)data.value.pallets[index]=updated;
    if(detailPallet.value?.id===updated.id)detailPallet.value=updated;
    notice.value=`已从托盘移除照片 · ${updated.location}`;
  }catch(e){message.value=errorMessage(e)}finally{busy.value=false}
}
const removeDialog=ref<HTMLDialogElement>(),removing=ref<WarehousePallet>(),removeError=ref('');
async function requestRemove(p:WarehousePallet){if(busy.value)return;removing.value=data.value.pallets.find(row=>row.id===p.id)??p;removeError.value='';await nextTick();removeDialog.value?.showModal()}
async function remove(){
  const p=removing.value;if(busy.value||!p)return;
  busy.value=true;removeError.value='';
  try{await warehouseApi.remove(p.id,p.version);data.value.pallets=data.value.pallets.filter(row=>row.id!==p.id);notice.value=`已移除托盘 · ${p.location}`;removeDialog.value?.close()}
  catch(e){removeError.value=errorMessage(e)}finally{busy.value=false}
}

async function openLinkedPallet(){const id=Number(route.query.palletId);if(!id)return;const p=rackData.value.pallets.find(p=>p.id===id);if(p)await openDetail(p);else notice.value='对应货架托盘已不存在，请刷新后核对。'}
function clearPalletLink(){if(route.path==='/warehouse'&&route.query.palletId){const query={...route.query};delete query.palletId;void router.replace({query})}}
watch(()=>route.query.palletId,openLinkedPallet);
onMounted(async()=>{await load();await openLinkedPallet()});
</script>
<template>
  <div class="page wide warehouse-page">
    <div class="warehouse-heading"><AiAssistant :scope="filters"/><div class="warehouse-brand"><strong>TIRI 仓库</strong><span>货位与托盘实时看板</span></div><button class="btn btn-primary" :disabled="loading||busy||!racks.length" @click="openForm()">＋ 录入托盘</button></div>
    <p v-if="message" class="error-text" role="alert">{{message}} <button class="btn btn-secondary" :disabled="loading" @click="load">重试</button></p>
    <p v-if="notice" class="notice" role="status">{{notice}}<button aria-label="关闭提示" @click="notice=''">×</button></p>
    <section class="stock-results" aria-labelledby="stock-list-title" :aria-busy="loading">
      <div class="stock-filters card">
        <div class="field search-field"><label for="warehouse-search">查找物料或托盘</label><div class="search-control"><input id="warehouse-search" :value="filters.query" @input="search(($event.target as HTMLInputElement).value)" name="warehouse-search" autocomplete="off" :spellcheck="false" class="input" type="search" placeholder="产品、物料批次、BATCH、生产编号、SKU 或货位…"><button v-if="filters.query" class="search-clear" type="button" aria-label="清空搜索" @click="search('')">×</button></div></div>
        <div class="field"><label for="warehouse-row">排号</label><select id="warehouse-row" name="warehouse-row" class="select" :value="filters.row" @change="changeScope({row:($event.target as HTMLSelectElement).value})"><option value="">全部排号</option><option v-for="rack in racks" :key="rack.id" :value="rack.name">{{rack.name}} 排</option></select></div>
        <div class="field"><label for="warehouse-material-kind">物料类型</label><select id="warehouse-material-kind" class="select" v-model="filters.finished"><option :value="undefined">全部类型</option><option :value="true">成品</option><option :value="false">非成品</option></select></div>
        <button v-if="hasScopeFilters" class="reset-filters" type="button" @click="clearFilters">重置筛选</button>
      </div>
    </section>
    <WarehouseLocationBoard :data="rackData" :filters="filters" :loading="loading" @select="selectArea" @select-lane="selectBoardLane" @clear="clearLocation"/>
    <section aria-labelledby="stock-list-title" :aria-busy="loading">
      <div v-if="hasFilters" class="active-filters" aria-label="当前筛选条件">
        <button v-if="filters.query" @click="filters.query=''" :aria-label="`清除关键词 ${filters.query}`">关键词：{{filters.query}} ×</button>
        <button v-if="filters.row" @click="changeScope({row:''})">{{filters.row}} 排 ×</button>
        <button v-if="selectedArea" @click="filters.areaId=undefined;filters.lane=''">货位：{{selectedArea.name}}{{lane?' · '+laneLabels[lane]:''}} ×</button>
        <button v-if="filters.finished!==undefined" @click="filters.finished=undefined">{{filters.finished?'成品':'非成品'}} ×</button>
        <button class="clear-filters" @click="clearFilters">清除全部筛选</button>
      </div>
      <div class="results-heading"><div class="results-title"><h2 id="stock-list-title">{{viewMode==='pallet'?'托盘明细':'物料汇总'}} <span role="status">{{loaded?(viewMode==='pallet'?`找到 ${visible.length} 托`:`当前范围 ${materials.length} 种物料`):'等待读取'}}</span></h2><button v-if="boardFilterLabel" class="location-filter-chip" type="button" :aria-label="`取消筛选 ${boardFilterLabel}`" @click="clearLocation">已筛选：{{boardFilterLabel}} <span aria-hidden="true">×</span></button></div><div class="view-switch" role="group" aria-label="查看方式"><button :aria-pressed="viewMode==='pallet'" @click="viewMode='pallet'">按托盘查看</button><button :aria-pressed="viewMode==='material'" @click="viewMode='material'">按物料汇总</button></div></div>
      <p v-if="loading&&!loaded" class="card empty" role="status">正在读取托盘…</p>
      <div v-else-if="!loaded" class="card empty"><strong>暂时无法读取仓库数据</strong><p>请检查网络后重试。</p><button class="btn btn-secondary" :disabled="loading" @click="load">重新加载</button></div>
      <div v-else-if="viewMode==='pallet'?!visible.length:!materials.length" class="card empty"><strong>{{hasFilters?'当前条件下没有托盘':'仓库还没有录入托盘'}}</strong><p>{{hasFilters?'该货位可能尚未录入，或托盘不符合其他筛选条件。':'可直接录入第一个托盘。'}}</p><button v-if="hasFilters" class="btn btn-secondary" @click="clearFilters">清除全部筛选</button></div>
      <WarehouseMaterialSummary v-else-if="viewMode==='material'" :materials="materials"/>
      <div v-else class="pallet-columns">
        <section v-for="laneName in ['UPPER','MIDDLE','LOWER','AISLE']" :key="laneName" class="pallet-column" :aria-label="laneLabels[laneName]">
          <h3>{{laneLabels[laneName]}} <span>{{palletsByLane[laneName]?.length||0}} 托</span></h3>
          <div class="pallet-column-list"><WarehousePalletCard v-for="p in palletsByLane[laneName]" :key="p.id" :pallet="p" :busy="busy||loading" collapse-items @detail="openDetail(p)" @append="openForm(p,true)" @duplicate="openForm(p,false,true)" @edit="openForm(p)" @photos="addPalletPhotos(p,$event)" @delete-photo="deletePalletPhoto(p,$event)" @remove="requestRemove(p)"/></div>
        </section>
      </div>
    </section>
    <dialog ref="detailDialog" @close="clearPalletLink" class="warehouse-dialog" aria-labelledby="pallet-detail-title"><header class="dialog-heading"><h2 id="pallet-detail-title">托盘详情</h2><button class="btn btn-secondary" @click="detailDialog?.close()">关闭</button></header><WarehousePalletCard v-if="detailPallet" :pallet="detailPallet" :busy="busy||loading" :interactive="false" @append="detailDialog?.close();openForm(detailPallet,true)" @duplicate="detailDialog?.close();openForm(detailPallet,false,true)" @edit="detailDialog?.close();openForm(detailPallet)" @photos="addPalletPhotos(detailPallet,$event)" @delete-photo="deletePalletPhoto(detailPallet,$event)" @remove="detailDialog?.close();requestRemove(detailPallet)"/></dialog>
    <dialog ref="removeDialog" class="warehouse-dialog remove-dialog" aria-labelledby="remove-title" aria-describedby="remove-description" @cancel="busy&&$event.preventDefault()">
      <h2 id="remove-title">移除这个托盘？</h2>
      <div v-if="removing" class="remove-summary"><p>{{removing.location}}</p><ul><li v-for="(item,index) in removing.items" :key="index">{{item.productName}} · {{item.quantity==null?'数量未知':`${item.quantity.toLocaleString()} ${item.unit||''}`}}</li></ul></div>
      <p id="remove-description" class="hint">移除后将释放该位置。此操作不会修改生产任务或流转记录。</p>
      <p v-if="removeError" class="error-text" role="alert">{{removeError}}</p>
      <div class="confirm-actions"><button autofocus class="btn btn-secondary" :disabled="busy" @click="removeDialog?.close()">取消</button><button class="btn btn-danger" :disabled="busy" @click="remove">{{busy?'正在移除…':'确认移除托盘'}}</button></div>
    </dialog>

    <dialog ref="formDialog" class="warehouse-dialog" aria-label="托盘录入与编辑" @cancel.prevent><WarehousePalletForm :key="formKey" :areas="orderedAreas" :pallets="rackData.pallets" :products="products" :pallet="editing" :append="appendMode" :duplicate="duplicateMode" :initial-area-id="initialArea" :initial-lane="initialLane" @saved="saved" @cancel="formDialog?.close()"/></dialog>
  </div>
</template>
<style scoped>
.warehouse-nav{display:flex;gap:8px;border-bottom:1px solid var(--line);margin:16px 0 22px}.warehouse-nav a{padding:12px 16px;color:var(--muted);text-decoration:none;min-height:44px}.warehouse-nav a[aria-current]{color:var(--blue);border-bottom:3px solid var(--blue);font-weight:700}
.note-more{margin-left:12px;text-decoration:underline}.view-switch{display:flex;flex-shrink:0;border:1px solid var(--line);border-radius:7px;overflow:hidden}.view-switch button{min-height:44px;padding:8px 12px;border:0;background:white;color:var(--blue);font-size:12px;cursor:pointer}.view-switch button[aria-pressed=true]{background:var(--blue);color:white}.view-switch button:hover{box-shadow:inset 0 0 0 2px #9bbaca}.view-switch button:focus-visible{outline:2px solid var(--blue);outline-offset:-4px}.warehouse-dialog{overscroll-behavior:contain}@media(max-width:420px){.results-heading{flex-wrap:wrap}}
.warehouse-heading{display:flex;justify-content:space-between;align-items:center;gap:16px}.warehouse-heading>.btn{flex-shrink:0}.eyebrow{font-size:11px;letter-spacing:.1em;color:var(--muted);margin:0 0 6px}.metrics-grid{display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:12px;margin-top:6px}.metric-card{padding:14px 16px}.metric-card h2{font-size:12px;font-weight:500;margin:0;color:var(--muted)}.metric-card p{display:flex;align-items:baseline;gap:6px;margin:7px 0 4px;color:var(--blue)}.metric-card strong{font:700 28px Consolas,monospace;font-variant-numeric:tabular-nums}.metric-card p span{font-size:12px;color:var(--muted)}.metric-note{font-size:11px;color:var(--muted)}.warehouse-toolbar{display:flex;justify-content:space-between;align-items:flex-start;gap:12px;margin:12px 0}.toolbar-actions{display:flex;gap:6px;flex-wrap:wrap;flex-shrink:0}.toolbar-actions .btn{font-size:12px}.scope-note{font-size:12px;color:var(--muted);max-width:600px}.scope-note summary{cursor:pointer;min-height:44px;align-content:center;color:var(--blue)}.scope-note p{line-height:1.8;margin:0 0 8px}.notice{display:flex;justify-content:space-between;align-items:center;background:var(--soft-green);color:var(--green);padding:8px 12px;font-size:13px;border-radius:8px;overflow-wrap:anywhere}.notice button{border:0;background:none;font-size:22px;min-width:40px;min-height:40px;cursor:pointer}.stock-results{margin-top:18px}.stock-filters{display:grid;grid-template-columns:minmax(200px,1fr) 130px 120px auto;align-items:end;gap:12px;padding:14px}.stock-filters label{font-size:12px}.unknown-filter{display:flex;align-items:center;gap:6px;min-height:44px;white-space:nowrap}.unknown-filter input{width:17px;height:17px;accent-color:var(--blue)}.active-filters{display:flex;flex-wrap:wrap;gap:6px;margin-top:10px}.active-filters button{min-height:36px;background:var(--soft-blue);color:var(--blue);font-size:12px;border:1px solid #cbdce5;border-radius:6px;padding:6px 10px;cursor:pointer;overflow-wrap:anywhere;max-width:100%}.active-filters .clear-filters{border-color:transparent;background:transparent;text-decoration:underline;text-underline-offset:3px}.results-heading{display:flex;justify-content:space-between;align-items:center;gap:10px;margin:16px 0 10px}.results-heading h2{font-size:16px;margin:0}.results-heading h2 span{font-size:12px;font-weight:400;margin-left:8px;color:var(--muted)}.pallet-grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:12px}.text-button{min-height:40px;border:0;background:none;padding:6px 8px;color:var(--blue);font-size:12px;cursor:pointer}.remove-dialog{max-width:480px}.remove-dialog h2{font-size:20px;margin-top:0}.remove-summary{background:#f5f8fa;border-radius:8px;padding:12px;font-size:13px;overflow-wrap:anywhere}.remove-summary p{color:var(--muted);margin:6px 0}.remove-summary ul{padding-left:20px;margin:8px 0 0;line-height:1.8}.confirm-actions{display:flex;justify-content:flex-end;gap:10px;margin-top:18px}.stock-photo img{display:block;width:112px;height:90px;object-fit:cover;border-radius:7px;border:1px solid var(--line)}
.warehouse-dialog{width:min(680px,calc(100vw - 24px));max-height:90dvh;overflow-y:auto;border:1px solid var(--line);border-radius:14px;padding:20px;color:var(--ink);background:#fff}.warehouse-dialog::backdrop{background:#122d3db3}.dialog-heading{display:flex;justify-content:space-between;align-items:center;gap:12px;margin-bottom:16px}.dialog-heading h2{font-size:20px;margin:0}.aisle-setting{display:flex;align-items:center;gap:8px;padding:12px 0;border-bottom:1px solid var(--line)}.aisle-setting>div{flex:1;min-width:0;display:grid;gap:5px;overflow-wrap:anywhere}.aisle-setting span{font-size:12px;color:var(--muted)}.aisle-form{display:grid;gap:12px;margin-top:20px}.aisle-form h3{margin:0;font-size:16px}.history-event{padding:14px 0;border-bottom:1px solid var(--line)}.history-event time{font-size:11px;color:var(--muted)}.history-event h3{font-size:14px;line-height:1.6;margin:5px 0;overflow-wrap:anywhere}.history-event>span{font-size:12px}.history-event details{font-size:12px;margin-top:8px;line-height:1.7;overflow-wrap:anywhere}.history-event summary{min-height:36px;cursor:pointer;color:var(--blue)}.history-event h4{margin:8px 0}.history-event p{margin:4px 0}.history-pages{display:flex;justify-content:space-between;align-items:center;padding-top:16px;font-size:13px}
@media(max-width:900px){.stock-filters{grid-template-columns:minmax(0,1fr) 1fr 1fr}.search-field{grid-column:1/-1}.unknown-filter{justify-content:flex-end}}@media(max-width:650px){.warehouse-heading{align-items:flex-start}.warehouse-heading .btn{font-size:12px;padding:9px}.warehouse-heading .page-lead{max-width:230px}.metrics-grid{grid-template-columns:repeat(2,minmax(0,1fr));gap:8px}.metric-card{padding:12px}.metric-card strong{font-size:26px}.warehouse-toolbar{flex-wrap:wrap;gap:0}.toolbar-actions{margin-left:auto}.pallet-grid{grid-template-columns:1fr}.stock-filters{gap:10px;padding:12px;grid-template-columns:repeat(2,minmax(0,1fr))}.unknown-filter{grid-column:1/-1;justify-content:flex-start}.warehouse-dialog{padding:16px}.results-heading h2 span{display:block;margin:5px 0 0}.active-filters button{min-height:44px}}
</style>
<style scoped>.metrics-grid{grid-template-columns:repeat(3,minmax(0,1fr))}</style>
<style scoped>
.pallet-columns{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:12px;align-items:start}
.pallet-column{min-width:0}
.pallet-column>h3{display:flex;justify-content:space-between;align-items:center;margin:0 0 8px;padding:9px 10px;border-bottom:2px solid var(--line);font-size:14px}
.pallet-column>h3 span{font-size:11px;color:var(--muted);font-weight:400}
.pallet-column-list{display:grid;gap:8px}
@media(max-width:900px){.pallet-columns{grid-template-columns:1fr}}
@media(max-width:650px){
  .pallet-columns{gap:18px}
  .pallet-column{padding-top:8px;border-top:3px solid var(--blue)}
  .pallet-column:nth-child(2){border-top-color:#267566}
  .pallet-column:nth-child(3){border-top-color:#b66a24}
  .pallet-column>h3{font-size:16px;margin:0 0 10px;padding:6px 2px 10px}
  .pallet-column>h3 span{font-size:13px}
  .pallet-column-list{gap:10px}
}
</style>

<style scoped>
.warehouse-page{max-width:1560px;width:100%;padding-inline:28px;box-sizing:border-box}
.warehouse-heading{display:grid;grid-template-columns:minmax(0,1fr) auto minmax(0,1fr);align-items:center;gap:16px;margin-bottom:18px}
.warehouse-heading>.btn{min-height:46px;border-radius:9px;padding:11px 20px;font-size:14px;white-space:nowrap}
.warehouse-heading>.btn:last-child{justify-self:end}
.warehouse-heading :deep(.ai-launch){margin:0}
.warehouse-heading :deep(.ai-launch button.ai-launch-button){display:inline-flex;align-items:center;gap:9px;min-height:46px;border:1px solid #9ab4c4;border-radius:9px;padding:10px 17px;background:#eaf2f7;color:#123e59;box-shadow:0 2px 5px #17364b12;font-size:15px;font-weight:750}
.warehouse-heading :deep(.ai-launch button.ai-launch-button:hover){background:#dcebf3;border-color:#789eb3;box-shadow:0 3px 8px #17364b1a}
.warehouse-heading :deep(.ai-launch button.ai-launch-button svg){width:19px;height:19px;fill:none;stroke:currentColor;stroke-width:1.7;stroke-linecap:round;stroke-linejoin:round}
.warehouse-brand{display:grid;justify-items:center;gap:3px;text-align:center;white-space:nowrap}
.warehouse-brand strong{color:#0f2942;font-size:21px;font-weight:750;letter-spacing:1px;line-height:1.2}
.warehouse-brand span{color:#64748b;font-size:12px;line-height:1.3}
.stock-results{margin-top:0;margin-bottom:20px}
.stock-filters{grid-template-columns:minmax(0,1fr) 180px 180px auto;gap:18px;padding:18px 20px;border-color:#dce5eb;border-radius:12px;box-shadow:0 2px 8px #17364b05}
.stock-filters .field{min-width:0}
.stock-filters label{display:block;margin-bottom:7px;color:#4d626f;font-size:12px;font-weight:650}
.stock-filters .input,.stock-filters .select{min-height:46px;height:46px;box-sizing:border-box;border-radius:8px;font-size:14px;width:100%}
.search-control{position:relative}
.search-control .input{padding-right:42px}
.search-control input[type=search]::-webkit-search-cancel-button{-webkit-appearance:none}
.search-clear{position:absolute;right:5px;top:50%;transform:translateY(-50%);width:36px;height:36px;border:0;border-radius:6px;background:transparent;color:#718391;font-size:24px;line-height:1;cursor:pointer}
.search-clear:hover{background:#edf3f6;color:#174a68}
.reset-filters{min-height:42px;padding:8px 10px;border:1px solid #dce5eb;border-radius:7px;background:#fff;color:#496577;font-size:12px;white-space:nowrap;cursor:pointer}
.reset-filters:hover{background:#f3f7f9;border-color:#bdcdd7}
.search-field{grid-column:auto}
.results-heading{margin:24px 0 18px;gap:16px}
.results-title{display:flex;align-items:center;flex-wrap:wrap;gap:10px}
.location-filter-chip{min-height:30px;padding:5px 9px;border:1px solid #cbdce5;border-radius:999px;background:#eaf2f6;color:#174a68;font-size:11px;cursor:pointer}
.location-filter-chip span{padding-left:5px;font-size:15px;vertical-align:-1px}
.location-filter-chip:hover{background:#dcebf2;border-color:#a8c3d2}
.results-heading h2{font-size:17px;line-height:1.5}
.results-heading h2 span{font-size:12px;color:#607582}
.view-switch{border-radius:8px}
.view-switch button{font-size:12px;padding-inline:16px}
.pallet-columns{display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:18px;align-items:start}
.pallet-columns:has(>.pallet-column .pallet-column-list:empty){grid-template-columns:repeat(auto-fit,minmax(min(100%,300px),1fr))}
.pallet-column:has(>.pallet-column-list:empty){grid-column:1/-1;order:1;border:1px dashed #dce5eb;border-radius:8px;padding:0 14px;background:#f4f7f9}
.pallet-column:has(>.pallet-column-list:empty)>h3{border:0;margin:0;padding:10px 0;font-size:12px;color:#718390}
.pallet-column>h3{margin:0 0 12px;padding:10px 4px;border-bottom:2px solid #d5e1e8;color:#263f4e;font-size:14px}
.pallet-column>h3 span{font-size:12px;color:#667d8b;font-variant-numeric:tabular-nums}
.pallet-column-list{gap:14px}
@media(min-width:901px) and (max-width:1199px){.pallet-columns{grid-template-columns:repeat(2,minmax(0,1fr))}}
@media(max-width:900px){.warehouse-page{padding-inline:20px}.pallet-columns{grid-template-columns:repeat(2,minmax(0,1fr))}.stock-filters{grid-template-columns:minmax(0,1fr) 140px 140px auto;gap:12px}}
@media(max-width:650px){.warehouse-page{padding-inline:12px}.warehouse-heading{gap:8px;margin-bottom:14px}.warehouse-heading>.btn{font-size:12px;padding:9px 10px}.warehouse-heading :deep(.ai-launch button){min-height:40px;padding:8px 10px;font-size:12px}.warehouse-brand{gap:2px}.warehouse-brand strong{font-size:17px;letter-spacing:.6px}.warehouse-brand span{font-size:10px}.stock-filters{grid-template-columns:repeat(2,minmax(0,1fr));padding:14px;gap:12px}.stock-filters .search-field{grid-column:1/-1}.reset-filters{grid-column:1/-1;justify-self:start}.pallet-columns,.pallet-columns:has(>.pallet-column .pallet-column-list:empty){grid-template-columns:minmax(0,1fr)}.pallet-column{padding-top:0;border-top:0}.results-heading{flex-wrap:wrap}.results-heading h2 span{display:inline;margin-left:8px}.pallet-column-list{gap:12px}}
@media(max-width:380px){.warehouse-heading{gap:4px}.warehouse-heading>.btn{font-size:11px;padding:8px 7px}.warehouse-heading :deep(.ai-launch button){font-size:11px;padding-inline:7px}.warehouse-brand strong{font-size:15px;letter-spacing:.4px}.warehouse-brand span{font-size:9px}}
</style>
