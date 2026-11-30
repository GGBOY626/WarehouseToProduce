<script setup lang="ts">
import { computed, nextTick, onMounted, onBeforeUnmount, ref } from "vue";
import { productionTasksApi } from "../api";
import { errorMessage } from "../api/http";
import { useAuth } from "../auth";
import type { ProductionTask } from "../types";
import ProductionTaskForm from "../components/ProductionTaskForm.vue";
import ProductionTaskCard from "../components/ProductionTaskCard.vue";
import CompletedTaskRow from "../components/CompletedTaskRow.vue";
import ProductionTaskPreview from "../components/ProductionTaskPreview.vue";
import { onBeforeRouteLeave, useRoute, useRouter } from 'vue-router';
import { readTaskListState, saveTaskListState } from '../utils/taskListState';
import { activeTask, attentionFirst } from '../utils/taskAttention';
import { searchCompletedTasks, sortCompletedTasks } from '../utils/completedTaskList';
const route=useRoute(), router=useRouter();
const overviewEntry=route.query.status==='active';
const savedListState = readTaskListState();
const expandedTaskIds = ref<number[]>(savedListState.expandedTaskIds ?? []);
function toggleShortages(id: number) {
  expandedTaskIds.value = expandedTaskIds.value.includes(id) ? expandedTaskIds.value.filter(value => value !== id) : [...expandedTaskIds.value, id];
}
const { authenticated } = useAuth();
const loading=ref(true);
const tasks = ref<ProductionTask[]>([]), message = ref(""), showForm = ref(false);
const editingTask = ref<ProductionTask>(), editDialog = ref<HTMLDialogElement>();
const editingPreviewIds = ref<number[]>([]);
function previewEditing(id: number, editing: boolean) {
  editingPreviewIds.value = editing ? [...new Set([...editingPreviewIds.value, id])] : editingPreviewIds.value.filter(value => value !== id);
}
function previewSaved(task: ProductionTask) {
  tasks.value = tasks.value.map(value => value.id === task.id ? task : value);
  if (task.status !== 'PREVIEW') previewEditing(task.id, false);
}
const active = computed(() => attentionFirst(tasks.value.filter(activeTask)));
const finished = computed(() => sortCompletedTasks(tasks.value.filter(t => t.status === 'COMPLETED')));
const completedQuery = ref('');
const visibleFinished = computed(() => searchCompletedTasks(finished.value, completedQuery.value));
const previews = computed(() => tasks.value.filter(t => t.status === 'PREVIEW').sort((a,b) => a.createdAt.localeCompare(b.createdAt) || a.id-b.id));
const showFinished = ref(false);
const showPreviews = ref(false);
const groups = computed(() => [showPreviews.value ? { title: '任务预告', tasks: previews.value } : showFinished.value ? { title: '已完成的任务', tasks: visibleFinished.value } : { title: '进行中的任务', tasks: active.value }]);
async function load() { try { const loaded = await productionTasksApi.list(); tasks.value = loaded.map(task => editingPreviewIds.value.includes(task.id) ? tasks.value.find(value => value.id === task.id) ?? task : task); message.value=""; } catch (e) { message.value = errorMessage(e); } finally { loading.value=false; } }
function closeTaskEditor(){editDialog.value?.close();editingTask.value=undefined}
async function editTaskOutput(task:ProductionTask){editingTask.value=task;await nextTick();if(!editDialog.value?.open)editDialog.value?.showModal()}
function taskSaved(task:ProductionTask){closeTaskEditor();showForm.value=false;showFinished.value=false;showPreviews.value=task.status==='PREVIEW';void load()}
async function unlinkTaskOutput(task:ProductionTask){
  if(!confirm(`确定取消任务“${task.name}”的成品关联吗？`))return;
  try{const updated=await productionTasksApi.unlinkOutput(task.id);tasks.value=tasks.value.map(value=>value.id===task.id?updated:value);message.value=""}
  catch(error){message.value=errorMessage(error)}
}
let refreshTimer: ReturnType<typeof setInterval>;
function refreshVisible(){ if(document.visibilityState === 'visible' && !showForm.value && !editingTask.value && !editingPreviewIds.value.length) void load(); }
onBeforeRouteLeave(() => { saveTaskListState({ scrollY: window.scrollY, expandedTaskIds: expandedTaskIds.value }); });
let mounted = true;
onMounted(async () => { if(overviewEntry)await router.replace({query:{...route.query,status:undefined,attention:undefined}}); await load(); if (!mounted) return; await nextTick(); window.scrollTo({ top: overviewEntry ? 0 : savedListState.scrollY, behavior: 'instant' }); refreshTimer=setInterval(refreshVisible,15000); window.addEventListener('focus',refreshVisible); });
onBeforeUnmount(() => { mounted=false; clearInterval(refreshTimer); window.removeEventListener('focus',refreshVisible); });
</script>
<template>
  <div class="page task-page">
    <div class="page-heading"><div><h1 class="page-title">生产任务</h1><p class="page-lead">查看任务备料情况、分批回仓产量及生产完成率。</p></div><button v-if="authenticated" class="btn btn-primary" @click="showForm = !showForm">{{ showForm ? '收起' : '＋ 新建任务' }}</button></div>
    <p v-if="message" class="form-alert" role="alert">{{ message }}</p>
    <ProductionTaskForm v-if="showForm && authenticated" @saved="taskSaved" @cancel="showForm = false" />
    <dialog ref="editDialog" class="task-edit-dialog" aria-labelledby="edit-task-title" @close="editingTask=undefined" @click.self="closeTaskEditor">
      <header><h2 id="edit-task-title">编辑生产任务</h2><button type="button" class="btn btn-secondary" @click="closeTaskEditor">关闭</button></header>
      <ProductionTaskForm v-if="editingTask" :key="editingTask.id" :task="editingTask" @saved="taskSaved" @cancel="closeTaskEditor" />
    </dialog>
    <div class="task-toolbar">
      <div class="task-filter" role="group" aria-label="任务状态">
        <button type="button" :aria-pressed="!showFinished&&!showPreviews" @click="showFinished=false;showPreviews=false">进行中 <span>{{ active.length }}</span></button>
        <button type="button" :aria-pressed="showPreviews" @click="showFinished=false;showPreviews=true">任务预告 <span>{{ previews.length }}</span></button>
        <button type="button" :aria-pressed="showFinished" @click="showFinished=true;showPreviews=false">已完成 <span>{{ finished.length }}</span></button>
      </div>
      <label v-if="showFinished" class="completed-search">
        <span class="sr-only">搜索已完成任务</span>
        <input v-model="completedQuery" class="input" type="search" autocomplete="off" placeholder="搜索任务名、成品或主料" aria-label="搜索已完成任务" />
      </label>
    </div>
    <section v-for="group in groups" :key="group.title" class="task-section" :aria-busy="loading" aria-labelledby="task-group-title">
      <div class="section-head"><h2 id="task-group-title" class="section-title">{{ group.title }}</h2><span class="task-count" role="status">{{ loading ? '读取中…' : showFinished && completedQuery.trim() ? `${group.tasks.length} / ${finished.length} 个任务` : `${group.tasks.length} 个任务` }}</span></div>
      <div v-if="loading" class="card empty" role="status">正在读取任务…</div>
      <div v-else-if="!group.tasks.length" class="card empty">{{ showFinished && completedQuery.trim() ? '没有匹配的已完成任务。' : `暂无${group.title}。` }}</div>
      <div v-else-if="showPreviews" class="preview-list">
        <ProductionTaskPreview v-for="task in previews" :key="task.id" :task="task" :authenticated="authenticated" @saved="previewSaved" @editing="previewEditing(task.id, $event)" />
      </div>
      <div v-else-if="showFinished" class="completed-task-list">
        <CompletedTaskRow v-for="task in group.tasks" :key="task.id" :task="task" />
      </div>
      <div v-else class="task-list">
        <ProductionTaskCard v-for="task in group.tasks" :key="task.id" :task="task" :expanded="expandedTaskIds.includes(task.id)" :authenticated="authenticated" @toggle="toggleShortages(task.id)" @associate-output="editTaskOutput(task)" @unlink-output="unlinkTaskOutput(task)" />
      </div>
    </section>
  </div>
</template>
<style scoped>
.task-page{max-width:1040px;padding-top:30px}
.page-heading{display:flex;justify-content:space-between;align-items:flex-start;gap:16px;margin-bottom:22px}
.page-heading>.btn{flex-shrink:0}.page-title{font-size:26px;letter-spacing:0}.page-lead{margin:8px 0 0;font-size:13px;line-height:1.6}
.task-toolbar{display:flex;align-items:center;justify-content:flex-start;flex-wrap:wrap;gap:12px;padding:14px 16px;background:var(--panel);border:1px solid var(--line);border-radius:var(--radius)}
.task-filter{display:inline-flex;gap:4px;padding:4px;background:#edf0f2;border-radius:9px;max-width:100%}
.task-filter button{display:flex;align-items:center;justify-content:center;gap:10px;min-height:40px;padding:8px 18px;border:1px solid transparent;border-radius:6px;background:transparent;color:var(--muted);font-size:13px;font-weight:650;cursor:pointer}
.task-filter button span{padding:1px 6px;min-width:24px;border-radius:4px;font-size:12px;font-variant-numeric:tabular-nums;background:rgba(23,33,38,.05)}
.task-filter button[aria-pressed="true"]{background:var(--panel);color:var(--blue);border-color:var(--line);box-shadow:0 1px 3px rgba(20,39,50,.07)}
.task-filter button[aria-pressed="true"] span{background:var(--soft-blue)}
.task-filter button:hover{color:var(--blue);background:var(--soft-blue)}
.task-filter button:active{border-color:var(--blue2)}
.task-filter button:focus-visible{outline:2px solid var(--blue2);outline-offset:2px}
.completed-search{flex:1 1 280px;max-width:430px;min-width:200px}.completed-search .input{min-height:40px;padding-block:8px;font-size:14px}
.task-section{margin-top:24px}.section-head{margin-bottom:12px}.section-title{font-size:15px;font-weight:650}.task-count{color:var(--muted);font-size:12px;font-variant-numeric:tabular-nums}
.task-list,.preview-list,.completed-task-list{display:grid;gap:8px}.form-alert{color:var(--red)}
.task-edit-dialog{width:min(900px,calc(100vw - 24px));max-height:90dvh;overflow:auto;padding:16px;border:1px solid var(--line);border-radius:8px;color:var(--ink);background:var(--panel);box-shadow:0 12px 40px #17212633}.task-edit-dialog::backdrop{background:#17212680}.task-edit-dialog>header{position:sticky;top:-16px;z-index:3;display:flex;align-items:center;justify-content:space-between;gap:12px;margin:-16px -16px 12px;padding:12px 16px;background:var(--panel);border-bottom:1px solid var(--line)}.task-edit-dialog h2{margin:0;font-size:18px}.task-edit-dialog :deep(.task-form){margin-top:0}
@media(max-width:600px){.task-page{padding-top:20px}.page-heading{gap:10px;margin-bottom:18px}.page-title{font-size:23px}.page-heading>.btn{min-height:44px;padding:8px 12px;font-size:13px}.page-lead{max-width:28em;font-size:12px}.task-toolbar{padding:10px 12px;gap:8px}.task-filter{width:100%}.task-filter button{flex:1;min-height:42px;padding-inline:8px;gap:5px;font-size:12px}.completed-search{flex:1 1 100%;min-width:0;max-width:none}.completed-search .input{min-height:44px}.task-section{margin-top:20px}.task-list{gap:12px}}
</style>
