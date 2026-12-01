<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from "vue";
import { productionTasksApi, productsApi } from "../api";
import { createProductionTaskPreview } from "../api/productionTaskActions";
import { errorMessage } from "../api/http";
import type { Photo, Product, ProductionTask, BoxPacking } from "../types";
import { initialBoxPacking } from "../utils/boxPacking";
import { preparePhoto } from "../utils/photo";
import { today } from "../utils/time";
import PhotoLightbox from "./PhotoLightbox.vue";
import SearchPicker from "./SearchPicker.vue";
const props = defineProps<{ task?: ProductionTask }>();
const emit = defineEmits<{ saved: [task: ProductionTask]; cancel: [] }>();
let nextKey = 0;
const newTarget = () => ({ key: nextKey++, productId: undefined as number | undefined, productName: "", targetQuantity: 0, baseUnit: "", materialBatches: [] as string[], materialCodes: [] as string[], productionNumbers: [] as string[], batchOptions: [] as string[], codeOptions: [] as string[], numberOptions: [] as string[] });
const form = ref({
  name: props.task?.name || "",
  targets: props.task?.targets.map(t => ({ key: nextKey++, productId: t.productId as number | undefined, productName: t.productName, targetQuantity: t.targetQuantity, baseUnit: t.baseUnit || "", materialBatches:t.materialBatches||[], materialCodes:t.materialCodes||[], productionNumbers:t.productionNumbers||[], batchOptions:t.materialBatches||[], codeOptions:t.materialCodes||[], numberOptions:t.productionNumbers||[] })) || [newTarget()],
  plannedDate: props.task?.plannedDate || today(),
  orderNo: props.task?.orderNo || "", feishuNo: props.task?.feishuNo || "",
  plannedQuantity: (props.task?.plannedQuantity ?? '') as number | '', productBatch: props.task?.productBatch || "",
  remarks: props.task?.remarks || ""
});
const outputEnabled = ref(!!props.task?.output);
const outputProductId = ref<number | undefined>(props.task?.output?.productId);
const outputQuantity = ref(props.task?.output?.targetQuantity || 0);
const outputUnit = ref(props.task?.output?.baseUnit || "");
const packagingEnabled = ref(!props.task?.output || !!props.task.output.boxesPerCarton);
const boxesPerCarton = ref<number | undefined>(props.task?.output?.boxesPerCarton ?? undefined);
const unitsPerBox = ref<number | undefined>(props.task?.output?.unitsPerBox ?? undefined);
const quantityBasis = ref<'BOX' | 'UNIT'>(props.task?.output?.quantityBasis || 'UNIT');
const primaryId = ref<number | undefined>(props.task?.output?.primaryMaterialProductId ?? props.task?.primaryMaterialProductId ?? undefined);
const cartonsPerPallet = ref<number | undefined>(props.task?.output?.cartonsPerPallet ?? undefined);
const primaryCartonsPerPallet = ref<number | undefined>(props.task?.primaryCartonsPerPallet ?? undefined);
const outputPackings = ref<BoxPacking[]>([]), packingChoice = ref('');
function choosePacking(){const p=outputPackings.value[Number(packingChoice.value)];if(p){boxesPerCarton.value=p.boxesPerCarton;unitsPerBox.value=p.unitsPerBox;cartonsPerPallet.value=p.cartonsPerPallet??undefined;}}
const primary = computed(() => form.value.targets.find(t => t.productId === primaryId.value) || form.value.targets.find(t => t.productId));
const hasReceipts = computed(() => !!props.task?.movements.some(m => m.direction === 'PRODUCTION_TO_WAREHOUSE' && !m.returnMovement));
const packagingLocked = computed(() => hasReceipts.value && !!props.task?.output?.boxesPerCarton);
const saving = ref(false), message = ref("");
const savedTask = ref<ProductionTask>();
const existingPhotos = ref<Photo[]>([...(props.task?.photos || [])]);
const photoLightbox = ref<InstanceType<typeof PhotoLightbox>>();
const files = ref<{ file: File; url: string; status: 'preparing' | 'ready' | 'uploading' | 'uploaded' | 'prepare-failed' | 'upload-failed'; progress: number }[]>([]);
const photoCount = computed(() => existingPhotos.value.length + files.value.filter(file => file.status !== 'uploaded').length);
const photoSlots = computed(() => Math.max(0, 10 - photoCount.value));
const deletingPhotoId = ref<number>();
const formElement = ref<HTMLFormElement>();
async function pickPhotos(event: Event) {
  const input = event.target as HTMLInputElement;
  const selected = Array.from(input.files || []);
  input.value = "";
  if (!selected.length) return;
  const accepted = selected.slice(0, photoSlots.value);
  if (accepted.length < selected.length) message.value = "每个生产任务最多上传 10 张照片。";
  for (const file of accepted) {
    const entry = { file, url: URL.createObjectURL(file), status: 'preparing' as 'preparing' | 'ready' | 'uploading' | 'uploaded' | 'prepare-failed' | 'upload-failed', progress: 0 };
    files.value.push(entry);
    try { entry.file = await preparePhoto(file); entry.status = 'ready'; }
    catch (error) { entry.status = 'prepare-failed'; message.value = error instanceof Error ? error.message : "照片处理失败，请重新选择。"; }
  }
}
function removePendingPhoto(index: number) {
  const [entry] = files.value.splice(index, 1);
  if (entry) URL.revokeObjectURL(entry.url);
}
async function deleteExistingPhoto(photo: Photo) {
  const taskId = savedTask.value?.id ?? props.task?.id;
  if (!taskId || deletingPhotoId.value) return;
  if (!confirm("确定删除这张照片？")) return;
  deletingPhotoId.value = photo.id;
  message.value = "";
  try {
    await productionTasksApi.deletePhoto(taskId, photo.id);
    existingPhotos.value = existingPhotos.value.filter(item => item.id !== photo.id);
    if (savedTask.value) savedTask.value.photos = existingPhotos.value;
  } catch (error) { message.value = errorMessage(error); }
  finally { deletingPhotoId.value = undefined; }
}
onBeforeUnmount(() => files.value.forEach(file => URL.revokeObjectURL(file.url)));
function selectMaterial(target: ReturnType<typeof newTarget>, p?: Product) {
  target.baseUnit = p?.baseUnit || ""; target.productName = p?.name || "";
  target.batchOptions=p?.materialBatches|| (p?.materialBatch?[p.materialBatch]:[]);target.codeOptions=p?.materialCodes||[p?.materialCode].filter(Boolean) as string[];target.numberOptions=p?.productionNumbers||[];
  target.materialBatches=[];target.materialCodes=[];target.productionNumbers=[];
}
function selectOutput(p?: Product) {
  outputUnit.value = p?.baseUnit || "";
  outputBatchOptions.value = p?.productionNumbers || [];
  outputCodeOptions.value = p?.materialCodes || [];
  outputNumberOptions.value = [];
  outputMaterialBatches.value = outputBatchOptions.value.length === 1 ? [...outputBatchOptions.value] : [];
  outputMaterialCodes.value = outputCodeOptions.value.length === 1 ? [...outputCodeOptions.value] : [];
  outputProductionNumbers.value = [];
  quantityBasis.value = p?.baseUnit === '盒' ? 'BOX' : 'UNIT';
  const packing=initialBoxPacking(p);
  boxesPerCarton.value=packing?.boxesPerCarton;unitsPerBox.value=packing?.unitsPerBox;
  cartonsPerPallet.value=packing?.cartonsPerPallet??undefined;outputPackings.value=p?.boxPackings||[];packingChoice.value='';
}
const outputBatchOptions = ref<string[]>(props.task?.output?.productionNumbers || []);
const outputCodeOptions = ref<string[]>(props.task?.output?.materialCodes || (props.task?.output?.materialCode ? [props.task.output.materialCode] : []));
const outputNumberOptions = ref<string[]>([]);
const outputMaterialBatches = ref<string[]>([...(props.task?.output?.materialBatches || props.task?.output?.productionNumbers || [])]);
const outputMaterialCodes = ref<string[]>([...(props.task?.output?.materialCodes || [])]);
const outputProductionNumbers = ref<string[]>([]);
onMounted(async () => {
  if (!props.task) return;
  try {
    const [materials, outputs] = await Promise.all([loadMaterials(''), loadOutputs('')]);
    for (const target of form.value.targets) {
      const product = materials.find(p => p.id === target.productId);
      if (!product) continue;
      target.codeOptions = product.materialCodes?.length ? product.materialCodes : [product.materialCode];
      target.numberOptions = product.productionNumbers || [];
      target.batchOptions = product.materialBatches || [];
    }
    const output = outputs.find(p => p.id === outputProductId.value);
    if (output) {
      outputCodeOptions.value = output.materialCodes || [];
      outputMaterialCodes.value = outputMaterialCodes.value.filter(code => outputCodeOptions.value.includes(code));
      outputNumberOptions.value = [];
      outputBatchOptions.value = output.productionNumbers || [];
      outputMaterialBatches.value = outputMaterialBatches.value.filter(batch => outputBatchOptions.value.includes(batch));
    }
  } catch (error) { message.value = errorMessage(error); }
});
async function loadOutputs(q: string): Promise<Product[]> {
  return (await productsApi.search(q, !!props.task, 'PRODUCTION_TO_WAREHOUSE')).filter(p => !p.quantityUnknown && (p.active || p.id === props.task?.output?.productId));
}
async function loadMaterials(q: string): Promise<Product[]> {
  return (await productsApi.search(q, !!props.task, 'WAREHOUSE_TO_PRODUCTION')).filter(p => p.active || props.task?.targets.some(t => t.productId === p.id));
}
async function save(asPreview = false) {
  if (saving.value) return;
  if (!formElement.value?.reportValidity()) return;
  if (!form.value.name.trim()) { message.value = "请填写任务名称。"; return; }
  const targets = form.value.targets;
  if (!form.value.plannedDate || targets.some(t => !t.productId || !Number.isSafeInteger(t.targetQuantity) || t.targetQuantity <= 0)) {
    message.value = "请填写每种物料的需求总数和计划日期。"; return;
  }
  if(form.value.plannedQuantity !== '' && (!Number.isSafeInteger(form.value.plannedQuantity) || form.value.plannedQuantity <= 0)){message.value='计划数量须为正整数，或留空。';return;}
  if (new Set(targets.map(t => t.productId)).size !== targets.length) { message.value = "同一种物料只填写一行需求总数，不需要按批次拆分。"; return; }
  if (outputEnabled.value && !outputProductId.value) { message.value = "请选择车间到仓库的成品物料。"; return; }
  if (outputEnabled.value && packagingEnabled.value && (!primary.value || !Number.isInteger(boxesPerCarton.value) || !Number.isInteger(unitsPerBox.value) || Number(boxesPerCarton.value) <= 0 || Number(unitsPerBox.value) <= 0 || Number(boxesPerCarton.value) * Number(unitsPerBox.value) > 2147483647)) {
    message.value = "请选择主料，并填写有效的每箱盒数和每盒数量。"; return;
  }
  if (outputEnabled.value && !packagingEnabled.value && (!Number.isSafeInteger(outputQuantity.value) || outputQuantity.value <= 0)) { message.value = "请填写原计划产量。"; return; }
  if(outputEnabled.value&&packagingEnabled.value){
    if(typeof cartonsPerPallet.value==='number' && (!Number.isInteger(cartonsPerPallet.value)||cartonsPerPallet.value<=0||cartonsPerPallet.value>2147483647)){message.value='每托盘箱数必须为正整数。';return;}
  }
  if(typeof primaryCartonsPerPallet.value==='number'&&(!Number.isInteger(primaryCartonsPerPallet.value)||primaryCartonsPerPallet.value<=0||primaryCartonsPerPallet.value>2147483647)){message.value='主料每托箱数必须为正整数。';return;}
  if (files.value.some(file => file.status === 'preparing')) { message.value = "照片正在准备，请稍候再保存。"; return; }
  if (files.value.some(file => file.status === 'prepare-failed')) { message.value = "存在处理失败的照片，请移除后重新选择。"; return; }
  saving.value = true; message.value = "";
  try {
    const packed = outputEnabled.value && packagingEnabled.value;
    const payload = { ...form.value, plannedQuantity: form.value.plannedQuantity === '' ? null : form.value.plannedQuantity, outputProductId: outputEnabled.value ? outputProductId.value : null,
      targetOutputQuantity: outputEnabled.value && !packed ? outputQuantity.value : null,
      outputBoxesPerCarton: packed ? boxesPerCarton.value : null, outputUnitsPerBox: packed ? unitsPerBox.value : null,
      outputQuantityBasis: packed ? quantityBasis.value : null, primaryMaterialProductId: props.task?.status === 'COMPLETED' ? primaryId.value ?? null : primary.value?.productId ?? null,
      primaryCartonsPerPallet: primary.value ? primaryCartonsPerPallet.value || null : null,
      outputCartonsPerPallet: packed && cartonsPerPallet.value ? cartonsPerPallet.value : null,
      outputMaterialBatches: outputMaterialBatches.value, outputMaterialCodes: outputMaterialCodes.value, outputProductionNumbers: outputProductionNumbers.value,
      targets: targets.map(t => ({ productId: t.productId, targetQuantity: t.targetQuantity, materialBatches:t.materialBatches, materialCodes:t.materialCodes, productionNumbers:t.productionNumbers })) };
    const taskId = props.task?.id ?? savedTask.value?.id;
    savedTask.value = taskId ? await productionTasksApi.update(taskId, payload) : asPreview ? await createProductionTaskPreview(payload) : await productionTasksApi.create(payload);
    existingPhotos.value = [...(savedTask.value.photos || existingPhotos.value)];
    for (const entry of files.value) {
      if (entry.status === 'uploaded') continue;
      entry.status = 'uploading'; entry.progress = 0;
      try {
        const photo = await productionTasksApi.uploadPhoto(savedTask.value.id, entry.file, progress => entry.progress = progress);
        existingPhotos.value.push(photo);
        entry.status = 'uploaded';
      } catch (error) {
        entry.status = 'upload-failed';
        throw error;
      }
    }
    savedTask.value.photos = [...existingPhotos.value];
    emit("saved", savedTask.value);
  } catch (e) { message.value = errorMessage(e); } finally { saving.value = false; }
}
</script>
<template>
  <form ref="formElement" class="card card-pad task-form" @submit.prevent="save()">
    <p class="hint">每种物料填写需求总数即可，不同批次的发料合计计算，批次明细仍可查看。找货确认在任务预告详情中完成。</p>
    <fieldset :disabled="saving">
      <label class="field"><span>任务名称 *</span><input class="input" v-model.trim="form.name" maxlength="100" required placeholder="例如：轻体粉第一批" /></label>
      <div v-for="(target, index) in form.targets" :key="target.key" class="target-row">
        <SearchPicker v-model="target.productId" :label="`所需物料 ${index + 1}`" placeholder="选择仓库发往车间的物料" :load="loadMaterials"
          :display="p => `${p.name} · ${(p.materialCodes?.length?p.materialCodes:[p.materialCode]).join(' / ')}`" @select="p => selectMaterial(target, p)" />
        <label v-if="target.codeOptions.length" class="field"><span>物料编码（可多选）</span><select class="select" v-model="target.materialCodes" multiple><option v-for="code in target.codeOptions" :key="code" :value="code">{{code}}</option></select></label>
        <label v-if="target.numberOptions.length" class="field"><span>生产编号（可多选）</span><select class="select" v-model="target.productionNumbers" multiple><option v-for="number in target.numberOptions" :key="number" :value="number">{{number}}</option></select></label>
        <label v-if="target.batchOptions.length" class="field"><span>物料批次（可多选）</span><select class="select" v-model="target.materialBatches" multiple><option v-for="batch in target.batchOptions" :key="batch" :value="batch">{{batch}}</option></select></label>
        <label class="field"><span>需求总数 * {{ target.baseUnit ? `（${target.baseUnit}）` : '' }}</span><input class="input" type="number" min="1" step="1" required v-model.number="target.targetQuantity" /></label>
        <button type="button" class="btn btn-secondary" :disabled="form.targets.length === 1" :aria-label="`移除物料 ${index + 1}`" @click="form.targets.splice(index, 1)">移除</button>
      </div>
      <button type="button" class="btn btn-secondary" @click="form.targets.push(newTarget())">＋ 添加所需物料</button>
      <p class="hint">主料默认是物料1：{{ primary?.productName || '请先选择物料1' }}（{{ primary?.baseUnit || '单位待定' }}）。</p>
      <label v-if="primary" class="field"><span>主料每托多少箱（可选）</span><input class="input" type="number" min="1" max="2147483647" step="1" v-model.number="primaryCartonsPerPallet" placeholder="例如 40；留空则不显示托盘进度" /></label>
      <label class="output-choice"><input type="checkbox" v-model="outputEnabled" :disabled="hasReceipts" /> 关联成品（车间 → 仓库，可稍后设置）</label>
      <div v-if="outputEnabled" class="output-plan">
        <fieldset :disabled="hasReceipts">
          <SearchPicker v-model="outputProductId" label="出货物料 / 成品" placeholder="选择车间送回仓库的物料" :load="loadOutputs" :display="p => `${p.name} · ${p.sku || p.materialCode || ''}`" @select="selectOutput" />
        </fieldset>
          <label v-if="outputCodeOptions.length" class="field"><span>SKU（可多选）</span><select class="select" v-model="outputMaterialCodes" multiple><option v-for="code in outputCodeOptions" :key="code" :value="code">{{code}}</option></select></label>
          <label v-if="outputNumberOptions.length" class="field"><span>生产编号（可多选）</span><select class="select" v-model="outputProductionNumbers" multiple><option v-for="number in outputNumberOptions" :key="number" :value="number">{{number}}</option></select></label>
          <label v-if="outputBatchOptions.length" class="field"><span>BATCH（可多选）</span><select class="select" v-model="outputMaterialBatches" multiple><option v-for="batch in outputBatchOptions" :key="batch" :value="batch">{{batch}}</option></select></label>
        <label v-if="task?.output && !task.output.boxesPerCarton" class="output-choice"><input type="checkbox" v-model="packagingEnabled" /> 补充包装换算和生产完成度</label>
        <fieldset v-if="packagingEnabled" :disabled="packagingLocked">
          <label v-if="outputPackings.length>1" class="field"><span>使用成品包装规格</span><select class="select" v-model="packingChoice" @change="choosePacking"><option value="" disabled>选择规格或在下方手动填写</option><option v-for="(p,index) in outputPackings" :key="index" :value="String(index)">{{p.boxesPerCarton}} 盒/箱 × {{p.unitsPerBox}} {{outputUnit}}/盒{{p.cartonsPerPallet ? ` · ${p.cartonsPerPallet} 箱/托盘` : ''}}</option></select></label>
          <div class="grid-2">
            <label class="field"><span>每箱装几盒 *</span><input class="input" type="number" min="1" step="1" required v-model.number="boxesPerCarton" placeholder="例如 28" /></label>
            <label class="field"><span>每盒成品数量 *（按盒登记时填写实际内装数）</span><input class="input" type="number" min="1" step="1" required v-model.number="unitsPerBox" placeholder="例如 30" /></label>
          </div>
          <label class="field"><span>成品入库数量的计量口径 *</span><select class="select" v-model="quantityBasis"><option value="BOX">按盒登记（数量代表成品盒数）</option><option value="UNIT">按单件登记（数量代表条 / 个数）</option></select></label>
          <p class="hint">成品产品的基础单位为“{{ outputUnit || '待选择' }}”，请选择与它实际登记方式一致的口径。完成度按成品折算的{{ primary?.baseUnit || '主料数量' }} ÷ 实际净发主料计算；内外盒分别列出预计耗用，不与主料混加。</p>
        </fieldset>
        <label v-else class="field"><span>原计划产量（{{ outputUnit }}）</span><input class="input" type="number" min="1" v-model.number="outputQuantity" /></label>
        <section v-if="packagingEnabled" class="forecast-config">
          <label class="field"><span>每托盘多少箱（可选）</span><input class="input" type="number" min="1" max="2147483647" step="1" v-model.number="cartonsPerPallet" placeholder="不填写则只显示箱数" /></label>
          <p class="hint">预计成品按主料实际净发量 1:1 计算，再按成品箱规折合箱数；净发量已扣除退料。此为理论产量，不改变原生产完成度。</p>
        </section>
        <p class="hint">最后一箱不足整箱时，在回仓记录中填写尾箱实际盒数，例如 1 尾箱 × 3 盒；未装箱的数量仍登记为散装。</p>
        <p v-if="packagingLocked" class="hint">已有回仓记录，成品、主料和包装换算保留原设置；新包装请另建任务。</p>
      </div>
      <div class="grid-2">
        <label class="field"><span>计划日期 *</span><input class="input" type="date" required v-model="form.plannedDate" /></label>
        <label class="field"><span>订单号（可选）</span><input class="input mono" maxlength="100" v-model.trim="form.orderNo" /></label>
        <label class="field"><span>飞书号（可选）</span><input class="input mono" maxlength="100" v-model.trim="form.feishuNo" /></label>
        <label class="field"><span>计划数量（可选）</span><input class="input mono" type="number" min="1" step="1" v-model.number="form.plannedQuantity" /></label>
        <label class="field"><span>产品批次（可选）</span><input class="input mono" maxlength="100" v-model.trim="form.productBatch" /></label>
      </div>
      <label class="field"><span>备注</span><textarea class="textarea" maxlength="1000" v-model.trim="form.remarks" /></label>
    </fieldset>
    <section class="task-photo-section" aria-labelledby="task-photo-title">
      <div class="photo-heading"><h3 id="task-photo-title">生产照片</h3><span>{{ photoCount }} / 10</span></div>
      <div v-if="existingPhotos.length || files.some(file => file.status !== 'uploaded')" class="task-photo-grid">
        <figure v-for="(photo, index) in existingPhotos" :key="photo.id">
          <button type="button" class="photo-open" :aria-label="`查看照片 ${index + 1}：${photo.originalName}`" @click="photoLightbox?.open(index, $event.currentTarget as HTMLElement)"><img :src="photo.url" :alt="photo.originalName" loading="lazy" /></button>
          <button type="button" class="photo-remove" :disabled="saving || deletingPhotoId === photo.id" :aria-label="`删除${photo.originalName}`" @click="deleteExistingPhoto(photo)">×</button>
        </figure>
        <figure v-for="(file, index) in files.filter(item => item.status !== 'uploaded')" :key="file.url" class="pending-photo">
          <img :src="file.url" alt="待上传照片" />
          <button type="button" class="photo-remove" :disabled="saving" aria-label="移除待上传照片" @click="removePendingPhoto(files.indexOf(file))">×</button>
          <span v-if="file.status === 'preparing'">正在准备…</span>
          <span v-else-if="file.status === 'ready'">已准备</span>
          <span v-else-if="file.status === 'uploading'">上传 {{ file.progress }}%</span>
          <span v-else class="failed">上传失败，可重试</span>
        </figure>
      </div>
      <div v-if="photoSlots" class="photo-actions">
        <label class="btn btn-secondary">拍照<input class="sr-only" type="file" accept="image/*" capture="environment" :disabled="saving" @change="pickPhotos" /></label>
        <label class="btn btn-secondary">从相册选择<input class="sr-only" type="file" accept="image/*" multiple :disabled="saving" @change="pickPhotos" /></label>
      </div>
    </section>
    <PhotoLightbox ref="photoLightbox" :photos="existingPhotos" />
    <p v-if="message" class="form-alert" role="alert">{{ message }}</p>
    <div class="form-actions"><template v-if="task"><button class="btn btn-primary" :disabled="saving">{{ saving ? '保存中…' : '保存修改' }}</button></template><template v-else><button type="button" class="btn btn-primary" :disabled="saving" @click="save(false)">{{ saving ? '保存中…' : '创建进行中任务' }}</button><button type="button" class="btn btn-secondary" :disabled="saving" @click="save(true)">{{ saving ? '保存中…' : '创建任务预告' }}</button></template><button type="button" class="btn btn-secondary" :disabled="saving" @click="emit('cancel')">取消</button></div>
  </form>
</template>
<style scoped>
.forecast-config{display:grid;gap:12px;border-top:1px solid var(--line);padding-top:14px}
.output-choice{display:flex;align-items:center;gap:8px}.output-choice input{width:18px;height:18px}.output-plan{display:grid;gap:12px;padding:14px;background:#f3f7f8;border-radius:8px}.task-form,fieldset{display:grid;gap:16px}.task-form{margin-top:16px}fieldset{padding:0;border:0;min-width:0}.target-row{display:grid;grid-template-columns:minmax(0,2fr) minmax(0,1fr) auto;gap:12px;align-items:end;border-bottom:1px solid #e5ecee;padding-bottom:16px}.target-row>*{min-width:0}fieldset>.btn{justify-self:start}.form-actions{display:flex;gap:10px}.form-alert{color:#8f1d25}.hint{margin:0}@media(max-width:600px){.target-row{grid-template-columns:minmax(0,1fr)}.target-row>.btn{justify-self:start}}
.task-photo-section{display:grid;gap:10px}.photo-heading{display:flex;align-items:center;justify-content:space-between;gap:12px}.photo-heading h3{margin:0;font-size:14px;font-weight:650}.photo-heading span{color:var(--muted);font-size:12px;font-variant-numeric:tabular-nums}.task-photo-grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(84px,1fr));gap:8px}.task-photo-grid figure{position:relative;aspect-ratio:1;margin:0;overflow:hidden;border:1px solid var(--line);border-radius:6px;background:#eef2f3}.task-photo-grid .photo-open{display:block;width:100%;height:100%;padding:0;border:0;background:transparent;cursor:zoom-in}.task-photo-grid .photo-open:focus-visible{outline:2px solid var(--blue);outline-offset:-2px}.task-photo-grid img{display:block;width:100%;height:100%;object-fit:cover}.photo-remove{position:absolute;top:4px;right:4px;display:grid;place-items:center;width:28px;height:28px;border:0;border-radius:50%;background:rgba(0,0,0,.7);color:#fff;font-size:19px;line-height:1;cursor:pointer}.photo-remove:disabled{opacity:.5}.pending-photo>span{position:absolute;left:0;right:0;bottom:0;padding:4px;background:rgba(0,0,0,.72);color:white;text-align:center;font-size:10px}.pending-photo>span.failed{background:#8f1d25}.photo-actions{display:flex;flex-wrap:wrap;gap:8px}.photo-actions label{position:relative;overflow:hidden;cursor:pointer}
@media(max-width:600px){.task-photo-grid{grid-template-columns:repeat(4,minmax(0,1fr))}}
</style>
