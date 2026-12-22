<script setup lang="ts">
import { computed, ref } from 'vue';
import type { WarehousePallet } from '../types/warehouse';
const props=withDefaults(defineProps<{pallet:WarehousePallet;busy:boolean;interactive?:boolean;collapseItems?:boolean}>(),{interactive:true,collapseItems:false});
const emit=defineEmits<{detail:[];append:[];duplicate:[];edit:[];photos:[files:File[]];deletePhoto:[photoId:number];remove:[]}>();
const pending=computed(()=>props.pallet.items.some(item=>item.quantity==null));
const expanded=ref(false);
const photoInput=ref<HTMLInputElement>();
const galleryInput=ref<HTMLInputElement>();
const visibleItems=computed(()=>props.collapseItems&&!expanded.value?props.pallet.items.slice(0,2):props.pallet.items);
function choosePhotos(){if(!props.busy&&((props.pallet.photos?.length||0)<10))photoInput.value?.click()}
function photosSelected(event:Event){const input=event.target as HTMLInputElement;const files=Array.from(input.files||[]);input.value='';if(files.length)emit('photos',files)}
</script>
<template>
  <article class="pallet-card card" :class="{clickable:interactive!==false}">
    <button v-if="interactive!==false" class="card-detail" aria-label="查看托盘详情" @click="emit('detail')"/>
    <header><strong class="location-tag">{{pallet.location}}</strong><div class="pallet-status"><input ref="photoInput" class="photo-picker" type="file" accept="image/*" capture="environment" :disabled="busy" @change="photosSelected"><input ref="galleryInput" class="photo-picker" type="file" accept="image/*" multiple :disabled="busy" @change="photosSelected"><button type="button" class="add-pallet-photo" :disabled="busy||(pallet.photos?.length||0)>=10" :title="(pallet.photos?.length||0)>=10?'每个托盘最多 10 张照片':'拍摄托盘照片'" aria-label="拍摄托盘照片" @click.stop="choosePhotos">＋</button><button type="button" class="gallery-pallet-photo" :disabled="busy||(pallet.photos?.length||0)>=10" aria-label="从相册选择托盘照片" @click.stop="galleryInput?.click()">相册</button><span class="status" :class="pending?'neutral':'ok'">{{pending?'待盘点':'已盘点'}}</span></div></header>
    <div v-if="pallet.photos?.length" class="pallet-photo-strip" aria-label="托盘照片">
      <div v-for="(photo,index) in pallet.photos" :key="photo.id" class="pallet-photo-thumb"><a :href="photo.url" target="_blank" rel="noopener" :aria-label="`新窗口查看托盘照片 ${index+1}`"><img :src="photo.url" :alt="`托盘照片 ${index+1}`" loading="lazy"></a><button type="button" class="delete-pallet-photo" :disabled="busy" :aria-label="`删除托盘照片 ${index+1}`" title="删除照片" @click.stop="emit('deletePhoto',photo.id)">×</button></div>
    </div>
    <p v-if="pallet.items.length>1" class="pallet-code">{{pallet.items.length}} 项物料</p>
    <div class="material-list">
      <section v-for="(item,index) in visibleItems" :key="index" class="stored-item">
        <a v-if="item.photoUrl" :href="item.photoUrl" target="_blank" rel="noopener" class="stock-photo" :aria-label="`查看${item.productName}照片（新窗口）`"><img :src="item.photoUrl" :alt="`${item.productName}照片`" width="56" height="56" loading="lazy"></a>
        <div class="material-content">
          <div class="material-heading"><h3>{{item.productName}} <small v-if="item.finished" class="finished-tag">成品</small></h3><div class="item-quantity"><strong v-if="item.quantity!=null">{{item.quantity.toLocaleString()}}<small v-if="item.unit"> {{item.unit}}</small></strong><span v-else class="unknown-quantity">数量未知</span></div></div>
          <div class="item-identity"><template v-if="item.finished"><span v-if="item.batch">BATCH <span class="mono">{{item.batch}}</span></span><span v-if="item.materialCode">SKU <span class="mono">{{item.materialCode}}</span></span></template><template v-else><span v-if="item.materialCode">物料编码 <span class="mono">{{item.materialCode}}</span></span><span v-if="item.productionNumber">生产编号 <span class="mono">{{item.productionNumber}}</span></span><span v-if="item.rawMaterialBatch" class="material-batch">物料批次 <span class="mono">{{item.rawMaterialBatch}}</span></span></template></div>
        </div>
      </section>
    </div>
    <button v-if="collapseItems&&pallet.items.length>2" class="items-toggle" type="button" :aria-expanded="expanded" @click="expanded=!expanded">{{expanded?'收起物料':`查看更多（另有 ${pallet.items.length-2} 种）`}}</button>
    <p v-if="pallet.notes" class="pallet-notes">备注：{{pallet.notes}}</p>
    <footer><div class="card-actions"><button class="text-button" :disabled="busy" @click="emit('append')">继续追加货物</button><button class="text-button" :disabled="busy" @click="emit('duplicate')">复制</button><button class="text-button edit-button" :disabled="busy" @click="emit('edit')">编辑/移位</button><button class="text-button danger" :disabled="busy" @click="emit('remove')">移除托盘</button></div></footer>
  </article>
</template>
<style scoped>
.pallet-card{position:relative;padding:10px 12px;min-width:0;align-self:start}.card-detail{position:absolute;inset:0;border:0;border-radius:inherit;background:transparent;cursor:pointer}.card-detail:focus-visible{outline:2px solid var(--blue);outline-offset:2px}.clickable:hover{border-color:#9bbaca}.stock-photo,.card-actions{position:relative;z-index:1}.pallet-card header{display:flex;align-items:center;justify-content:space-between;gap:8px}.location-tag{font-size:13px;color:var(--blue);overflow-wrap:anywhere}.status{flex-shrink:0}.pallet-code{display:flex;justify-content:space-between;gap:8px;font-size:11px;color:var(--muted);margin:4px 0 7px;overflow-wrap:anywhere}.pallet-code>span:last-child{white-space:nowrap}.material-list{display:grid;gap:7px}.stored-item{display:flex;gap:10px;min-width:0}.stored-item+.stored-item{border-top:1px solid #edf0f2;padding-top:7px}.stock-photo{flex-shrink:0}.stock-photo img{display:block;object-fit:cover;border-radius:6px;border:1px solid var(--line)}.material-content{min-width:0;flex:1}.material-heading{display:flex;justify-content:space-between;align-items:flex-start;gap:10px}.material-heading h3{min-width:0;font-size:15px;line-height:1.5;margin:0;overflow-wrap:anywhere}.item-quantity{max-width:100%;overflow-wrap:anywhere;display:flex;flex-direction:column;align-items:flex-end;gap:3px;flex-shrink:0;font-variant-numeric:tabular-nums}.item-quantity strong{font-size:17px;color:var(--blue)}.item-quantity small{font-size:12px;font-weight:400}.unknown-quantity,.cartons{font-size:11px;color:var(--muted);line-height:1.8}.item-identity{display:flex;flex-wrap:wrap;gap:4px 12px;margin-top:5px;font-size:11px;color:var(--muted);line-height:1.6;overflow-wrap:anywhere}.pallet-notes{font-size:12px;color:var(--muted);margin:10px 0;white-space:pre-wrap;overflow-wrap:anywhere;line-height:1.6}.pallet-card footer{display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:2px 8px;border-top:1px solid var(--line);margin-top:7px;padding-top:3px}.pallet-card time{font-size:11px;color:var(--muted)}.card-actions{display:flex;align-items:center;gap:2px;margin-left:auto}.text-button,.more-actions summary{min-height:40px;border:0;background:transparent;padding:10px 8px;color:var(--blue);font-size:12px;cursor:pointer;border-radius:5px}.edit-button{font-weight:700;background:var(--soft-blue);margin-inline:2px}.more-actions{position:relative}.more-actions summary{color:var(--muted);list-style:none}.more-actions summary::-webkit-details-marker{display:none}.more-actions[open] summary{background:#edf0f2}.more-actions>div{position:absolute;right:0;top:100%;z-index:4;min-width:110px;padding:4px;background:white;border:1px solid var(--line);border-radius:8px;box-shadow:0 5px 18px #17212618}.more-actions>div button{width:100%;min-height:44px}.danger{color:var(--red)}@media(max-width:420px){.pallet-card{padding:12px}.material-heading{flex-wrap:wrap;gap:3px}.item-quantity{flex-direction:row;align-items:baseline;gap:8px}.text-button,.more-actions summary{min-height:44px}.item-identity{gap:3px 8px}}
</style>
<style scoped>.finished-tag{display:inline-block;margin-left:4px;padding:1px 5px;border-radius:4px;background:#e7f4ed;color:#216b45;font-size:10px;font-weight:700;vertical-align:middle}.material-batch{background:#fff3c4;color:#8a5b00;padding:1px 4px;border-radius:3px}</style>
<style scoped>.items-toggle{position:relative;z-index:1;min-height:38px;margin-top:5px;padding:4px 0;border:0;background:transparent;color:var(--blue);font-size:12px;text-decoration:underline;text-underline-offset:3px;cursor:pointer}</style>
<style scoped>
.pallet-card{display:flex;flex-direction:column;min-height:176px;padding:16px;border:1px solid #dce5eb;border-radius:12px;box-shadow:0 2px 6px #17364b06}
.clickable:hover{border-color:#afc7d5;box-shadow:0 4px 12px #17364b0a}
.pallet-card header{align-items:flex-start;gap:12px;margin-bottom:10px}
.pallet-card header,.pallet-photo-strip{position:relative;z-index:1}
.pallet-status{display:flex;align-items:center;gap:6px;flex-shrink:0}
.add-pallet-photo{display:grid;place-items:center;width:28px;height:28px;border:1px solid #b9cbd6;border-radius:7px;background:#f3f8fa;color:#174a68;font-size:19px;line-height:1;cursor:pointer}
.gallery-pallet-photo{min-height:28px;padding:0 7px;border:1px solid #b9cbd6;border-radius:7px;background:#f3f8fa;color:#174a68;font-size:12px;cursor:pointer}.gallery-pallet-photo:focus-visible{outline:2px solid var(--blue);outline-offset:2px}.gallery-pallet-photo:disabled{opacity:.5;cursor:not-allowed}
.add-pallet-photo:hover:not(:disabled){background:#e2eff5;border-color:#8eafc2}
.add-pallet-photo:focus-visible{outline:2px solid var(--blue);outline-offset:2px}
.add-pallet-photo:disabled{opacity:.5;cursor:not-allowed}
.photo-picker{position:absolute;width:1px;height:1px;overflow:hidden;clip:rect(0,0,0,0);clip-path:inset(50%);white-space:nowrap}
.pallet-photo-strip{display:flex;align-items:center;flex-wrap:wrap;gap:8px;margin:-2px 0 10px}
.pallet-photo-thumb{position:relative;width:52px;height:52px}
.pallet-photo-strip a,.pallet-photo-strip img{display:block;width:52px;height:52px}
.pallet-photo-strip img{object-fit:cover;border:1px solid var(--line);border-radius:6px}
.delete-pallet-photo{position:absolute;top:-5px;right:-5px;display:grid;place-items:center;width:22px;height:22px;padding:0;border:1px solid white;border-radius:50%;background:#963f3d;color:white;font-size:17px;line-height:1;cursor:pointer;box-shadow:0 1px 4px #0003}
.delete-pallet-photo:hover:not(:disabled){background:#7c302e}
.delete-pallet-photo:disabled{opacity:.55;cursor:not-allowed}
.location-tag{font-size:13px;font-weight:750;line-height:24px;letter-spacing:.01em}
.pallet-card header .status{min-height:24px;padding:3px 8px;line-height:18px;border-radius:6px;font-size:10px;white-space:nowrap}
.status.neutral{background:#f0f3f5;color:#60717d}
.status.ok{background:#eaf5ef;color:#28674f}
.pallet-code{margin:-4px 0 10px;font-size:11px;color:#74838e}
.material-list{gap:12px}
.stored-item{gap:10px}
.stored-item+.stored-item{border-top:1px solid #edf1f4;padding-top:12px}
.material-heading{display:grid;grid-template-columns:minmax(0,1fr) auto;align-items:start;gap:10px}
.material-heading h3{font-size:14px;line-height:1.6;font-weight:650;overflow-wrap:break-word;word-break:normal;color:#243b49}
.item-quantity{max-width:120px;line-height:1.6;text-align:right}
.item-quantity strong{font-size:18px;line-height:1.4;font-weight:700;letter-spacing:-.02em}
.item-quantity small{font-size:11px;letter-spacing:0;color:#536e7f}
.unknown-quantity{font-size:11px;color:#d97706;white-space:nowrap;line-height:22px}
.finished-tag{margin-left:3px;padding:1px 5px;line-height:16px;font-size:10px;font-weight:600}
.item-identity{gap:5px 10px;margin-top:7px;font-size:10px;line-height:1.8;color:#687e8b}
.item-identity>span{max-width:100%;overflow-wrap:anywhere}
.material-batch{background:#fff6dc;color:#856126;border-radius:4px;padding:1px 5px}
.items-toggle{align-self:flex-start;margin-top:8px;min-height:36px;font-size:11px;line-height:1.5;text-underline-offset:4px}
.pallet-notes{font-size:11px;line-height:1.7;color:#6a7e8a}
.pallet-card footer{margin-top:14px;padding-top:10px;border-top:1px solid #e8eef2;gap:0}
.card-actions{display:flex;flex-wrap:wrap;justify-content:flex-end;width:100%;margin-left:0;gap:6px}
.text-button{flex:0 0 auto;min-height:36px;padding:7px 9px;white-space:nowrap;font-size:11px;line-height:20px;border-radius:6px;color:#476578}
.text-button:hover:not(:disabled){background:#f0f5f8}
.edit-button{margin:0;background:#edf4f8;color:#174a68;font-weight:700}
.danger{color:#a14e4c;background:transparent}
.danger:hover:not(:disabled){background:#fdf0ef;color:#9e3535}
.text-button:disabled{opacity:.5;cursor:not-allowed}
.text-button:focus-visible,.items-toggle:focus-visible{outline:2px solid var(--blue);outline-offset:2px}
@media(max-width:420px){.pallet-card{padding:14px;min-height:0}.material-heading{gap:8px}.item-quantity{flex-direction:column;align-items:flex-end}.card-actions{gap:4px}.text-button{min-height:40px;padding-inline:8px}.item-identity{gap:4px 8px}}
</style>
