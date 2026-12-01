package nz.co.warehouse.production;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import nz.co.warehouse.common.BusinessException;
import nz.co.warehouse.movement.*;
import nz.co.warehouse.product.*;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@Service @RequiredArgsConstructor
public class ProductionTaskService {
    private final ProductionTaskRepository tasks;
    private final ProductionDailyReportRepository dailyReports;
    private final ProductionTaskPhotoRepository taskPhotos;
    private final ProductionTaskPhotoService taskPhotoService;
    private final MovementRepository movements;
    private final ProductService products;
    @Value("${app.business-zone:Pacific/Auckland}") private String zone;

    public record TargetRequest(@NotNull Long productId,@Positive long targetQuantity,@Size(max=100) String materialBatch,
                                Boolean found,@Size(max=255) String foundLocation,List<@Size(max=100) String> materialBatches,List<@Size(max=100) String> materialCodes,List<@Size(max=100) String> productionNumbers) {
        public TargetRequest(Long productId,long targetQuantity){this(productId,targetQuantity,null,null,null,null,null,null);}
        public TargetRequest(Long productId,long targetQuantity,String materialBatch){this(productId,targetQuantity,materialBatch,null,null,null,null,null);}
        public TargetRequest(Long productId,long targetQuantity,String materialBatch,Boolean found,String foundLocation){this(productId,targetQuantity,materialBatch,found,foundLocation,null,null,null);}
    }
    public record BatchSelection(@NotNull Long productId,@Size(max=100) String materialBatch,String materialCode,String productionNumber) {
        public BatchSelection { materialBatch=materialBatch==null||materialBatch.isBlank()?null:materialBatch.trim(); }
        public BatchSelection(Long productId,String materialBatch){this(productId,materialBatch,null,null);}
    }
    public record LinkRequest(@NotEmpty List<@Valid BatchSelection> items,@NotNull MovementEnums.Direction direction,boolean returnMovement) {}
    public record SaveRequest(Long productId,Long targetQuantity,@NotNull LocalDate plannedDate,
                              @Size(max=100) String batchNo,@Size(max=1000) String remarks,
                              List<@NotNull @Valid TargetRequest> targets, Long outputProductId, @Positive Long targetOutputQuantity, @Size(max=100) String name,@Size(max=100) String outputMaterialBatch,
                              @Positive Integer outputBoxesPerCarton,@Positive Integer outputUnitsPerBox,
                              ProductionTask.OutputQuantityBasis outputQuantityBasis,Long primaryMaterialProductId,
                              @Positive Integer outputCartonsPerPallet,@Positive Long yieldMaterialQuantity,@Positive Long yieldOutputQuantity,
                              @Size(max=100) String orderNo,@Size(max=100) String feishuNo,@Positive Long plannedQuantity,@Size(max=100) String productBatch,
                              List<@Size(max=100) String> outputMaterialBatches,List<@Size(max=100) String> outputMaterialCodes,List<@Size(max=100) String> outputProductionNumbers,
                              @Positive Integer primaryCartonsPerPallet) {
        public SaveRequest(Long productId,Long targetQuantity,LocalDate plannedDate,String batchNo,String remarks,List<TargetRequest> targets,Long outputProductId,Long targetOutputQuantity,String name,String outputMaterialBatch,Integer outputBoxesPerCarton,Integer outputUnitsPerBox,ProductionTask.OutputQuantityBasis outputQuantityBasis,Long primaryMaterialProductId,Integer primaryCartonsPerPallet){
            this(productId,targetQuantity,plannedDate,batchNo,remarks,targets,outputProductId,targetOutputQuantity,name,outputMaterialBatch,outputBoxesPerCarton,outputUnitsPerBox,outputQuantityBasis,primaryMaterialProductId,null,null,null,null,null,null,null,null,null,null,primaryCartonsPerPallet);
        }
        public SaveRequest(Long productId,Long targetQuantity,LocalDate plannedDate,String batchNo,String remarks,List<TargetRequest> targets,Long outputProductId,Long targetOutputQuantity,String name,String outputMaterialBatch,Integer outputBoxesPerCarton,Integer outputUnitsPerBox,ProductionTask.OutputQuantityBasis outputQuantityBasis,Long primaryMaterialProductId,Integer outputCartonsPerPallet,Long yieldMaterialQuantity,Long yieldOutputQuantity,String orderNo,String feishuNo,Long plannedQuantity,String productBatch,List<String> outputMaterialBatches,List<String> outputMaterialCodes,List<String> outputProductionNumbers){
            this(productId,targetQuantity,plannedDate,batchNo,remarks,targets,outputProductId,targetOutputQuantity,name,outputMaterialBatch,outputBoxesPerCarton,outputUnitsPerBox,outputQuantityBasis,primaryMaterialProductId,outputCartonsPerPallet,yieldMaterialQuantity,yieldOutputQuantity,orderNo,feishuNo,plannedQuantity,productBatch,outputMaterialBatches,outputMaterialCodes,outputProductionNumbers,null);
        }
        public SaveRequest(Long productId,Long targetQuantity,LocalDate plannedDate,String batchNo,String remarks,List<TargetRequest> targets,Long outputProductId,Long targetOutputQuantity,String name,String outputMaterialBatch,Integer outputBoxesPerCarton,Integer outputUnitsPerBox,ProductionTask.OutputQuantityBasis outputQuantityBasis,Long primaryMaterialProductId,Integer outputCartonsPerPallet,Long yieldMaterialQuantity,Long yieldOutputQuantity,String orderNo,String feishuNo,Long plannedQuantity,String productBatch){
            this(productId,targetQuantity,plannedDate,batchNo,remarks,targets,outputProductId,targetOutputQuantity,name,outputMaterialBatch,outputBoxesPerCarton,outputUnitsPerBox,outputQuantityBasis,primaryMaterialProductId,outputCartonsPerPallet,yieldMaterialQuantity,yieldOutputQuantity,orderNo,feishuNo,plannedQuantity,productBatch,null,null,null);
        }
        public SaveRequest(Long productId,Long targetQuantity,LocalDate plannedDate,String batchNo,String remarks,List<TargetRequest> targets,Long outputProductId,Long targetOutputQuantity,String name,String outputMaterialBatch,Integer outputBoxesPerCarton,Integer outputUnitsPerBox,ProductionTask.OutputQuantityBasis outputQuantityBasis,Long primaryMaterialProductId,Integer outputCartonsPerPallet,Long yieldMaterialQuantity,Long yieldOutputQuantity){
            this(productId,targetQuantity,plannedDate,batchNo,remarks,targets,outputProductId,targetOutputQuantity,name,outputMaterialBatch,outputBoxesPerCarton,outputUnitsPerBox,outputQuantityBasis,primaryMaterialProductId,outputCartonsPerPallet,yieldMaterialQuantity,yieldOutputQuantity,null,null,null,null);
        }
        public SaveRequest(Long productId,Long targetQuantity,LocalDate plannedDate,String batchNo,String remarks,List<TargetRequest> targets,Long outputProductId,Long targetOutputQuantity,String name,String outputMaterialBatch,Integer outputBoxesPerCarton,Integer outputUnitsPerBox,ProductionTask.OutputQuantityBasis outputQuantityBasis,Long primaryMaterialProductId){
            this(productId,targetQuantity,plannedDate,batchNo,remarks,targets,outputProductId,targetOutputQuantity,name,outputMaterialBatch,outputBoxesPerCarton,outputUnitsPerBox,outputQuantityBasis,primaryMaterialProductId,null,null,null);
        }
        public SaveRequest(Long productId,Long targetQuantity,LocalDate plannedDate,String batchNo,String remarks,List<TargetRequest> targets,Long outputProductId,Long targetOutputQuantity,String name,String outputMaterialBatch){
            this(productId,targetQuantity,plannedDate,batchNo,remarks,targets,outputProductId,targetOutputQuantity,name,outputMaterialBatch,null,null,null,null);
        }
        public SaveRequest(Long productId,Long targetQuantity,LocalDate plannedDate,String batchNo,String remarks,List<TargetRequest> targets,Long outputProductId,Long targetOutputQuantity,String name){
            this(productId,targetQuantity,plannedDate,batchNo,remarks,targets,outputProductId,targetOutputQuantity,name,null);
        }
        public SaveRequest(Long productId,Long targetQuantity,LocalDate plannedDate,String batchNo,String remarks,List<TargetRequest> targets,Long outputProductId,Long targetOutputQuantity){
            this(productId,targetQuantity,plannedDate,batchNo,remarks,targets,outputProductId,targetOutputQuantity,null);
        }
        public SaveRequest(Long productId,Long targetQuantity,LocalDate plannedDate,String batchNo,String remarks,List<TargetRequest> targets){
            this(productId,targetQuantity,plannedDate,batchNo,remarks,targets,null,null);
        }
        public SaveRequest(Long productId,long targetQuantity,LocalDate plannedDate,String batchNo,String remarks){
            this(productId,targetQuantity,plannedDate,batchNo,remarks,null);
        }
    }
    public record TargetResponse(Long productId,String productName,String materialCode,String baseUnit,long targetQuantity,Integer shortageCartonSize,
                                 long completedQuantity,int progressPercent,long issuedQuantity,long returnedQuantity,
                                 long shortageQuantity,int unknownQuantityCount,boolean materialTarget,BigDecimal estimatedUsedQuantity,
                                 BigDecimal theoreticalUsedQuantity,BigDecimal theoreticalReturnQuantity,String materialBatch,List<BatchResponse> batches,
                                 boolean found,String foundLocation,List<String> materialBatches,List<String> materialCodes,List<String> productionNumbers) {}
    public record BatchResponse(String materialBatch,String subBatch,long issuedQuantity,long returnedQuantity,long netQuantity,int unknownQuantityCount) {}
    public record MovementResponse(Long id,String recordNo,MovementEnums.Direction direction,boolean returnMovement,
                                   Instant movementTime,int totalCartons,long totalQuantity,List<String> productNames,MovementEnums.Status status,int unknownQuantityCount,String quantityUnit,List<MovementMaterialResponse> items) {}
    public record MovementMaterialResponse(Long productId,String productName,String materialCode,String materialBatch,String subBatch,String baseUnit,long totalCartons,long totalQuantity,long unknownQuantityCount,long looseUnits,List<MaterialQuantity.Packaging> packaging,Long totalBoxes) {}
    public record Response(Long id,Long productId,String productName,String baseUnit,long targetQuantity,LocalDate plannedDate,
                           String batchNo,ProductionTask.Status status,String remarks,long completedQuantity,int progressPercent,
                           int issueMovementCount,int returnMovementCount,List<MovementResponse> movements,Instant createdAt,Instant updatedAt,
                           List<TargetResponse> targets,OutputResponse output,String name,FinishedReceiptForecast forecast,
                           String orderNo,String feishuNo,Long plannedQuantity,String productBatch,LocalDate startDate,LocalDate endDate,
                           List<PhotoResponse> photos,Long primaryMaterialProductId,String primaryMaterialName,String primaryMaterialUnit,Integer primaryCartonsPerPallet) {}
    public record PhotoResponse(Long id,String url,String originalName,String mimeType,long fileSize,int width,int height,Instant createdAt) {}
    public record OutputResponse(Long productId,String productName,String materialCode,String baseUnit,long targetQuantity,
                                 long receivedQuantity,int progressPercent,int unknownQuantityCount,String materialBatch,
                                 Integer boxesPerCarton,Integer unitsPerBox,ProductionTask.OutputQuantityBasis quantityBasis,
                                 Long primaryMaterialProductId,String primaryMaterialName,String primaryMaterialUnit,Long netIssuedQuantity,
                                 BigDecimal producedQuantity,BigDecimal receivedBoxes,BigDecimal productionPercent,BigDecimal lossPercent,boolean provisional,
                                 Integer cartonsPerPallet,List<String> materialBatches,List<String> materialCodes,List<String> productionNumbers) {}
    public record LinkOption(Long id,String productName,String batchNo,String productBatch,ProductionTask.Status status,String name,Long outputProductId,
                             Integer outputBoxesPerCarton,Integer outputUnitsPerBox,ProductionTask.OutputQuantityBasis outputQuantityBasis,
                             Integer outputCartonUnits,Integer outputCartonsPerPallet,String outputPrimaryMaterialUnit,int nextPalletNo,List<SelectionResponse> targets,SelectionResponse output) {}
    public record SelectionResponse(Long productId,List<String> materialBatches,List<String> materialCodes,List<String> productionNumbers) {}

    @Transactional(readOnly=true) public List<Response> list(ProductionTask.Status status){
        List<ProductionTask> found=tasks.search(status);
        if(found.isEmpty())return List.of();
        Map<Long,List<PhotoResponse>> photosByTask=taskPhotos.findAllForTaskIds(found.stream().map(ProductionTask::getId).toList()).stream()
                .collect(java.util.stream.Collectors.groupingBy(p->p.getTask().getId(),LinkedHashMap::new,
                        java.util.stream.Collectors.mapping(this::photoResponse,java.util.stream.Collectors.toList())));
        return found.stream().map(task->response(task,photosByTask.getOrDefault(task.getId(),List.of()))).toList();
    }
    @Transactional(readOnly=true) public Response detail(long id){return response(get(id));}
    @Transactional public Response create(SaveRequest r){return create(r,ProductionTask.Status.IN_PROGRESS);}
    @Transactional public Response createPreview(SaveRequest r){return create(r,ProductionTask.Status.PREVIEW);}
    private Response create(SaveRequest r,ProductionTask.Status status){ProductionTask t=new ProductionTask();t.setStatus(status);apply(t,r,false);return response(tasks.saveAndFlush(t));}
    @Transactional public Response update(long id,SaveRequest r){ProductionTask t=get(id);apply(t,r,true);return response(t);}
    @Transactional public Response unlinkOutput(long id){
        ProductionTask task=get(id);
        if(task.getOutputProduct()==null)throw BusinessException.badRequest("TASK_OUTPUT_NOT_LINKED","该任务尚未关联成品。");
        boolean hasInboundMovement=movements.findByProductionTaskIdOrderByMovementTimeAsc(id).stream().anyMatch(m->
                m.getStatus()==MovementEnums.Status.ACTIVE&&m.getDirection()==MovementEnums.Direction.PRODUCTION_TO_WAREHOUSE);
        if(hasInboundMovement)throw BusinessException.badRequest("TASK_OUTPUT_IN_USE","已有车间到仓库的入库记录，不能取消关联。");
        task.setOutputProduct(null);task.setOutputMaterialBatch(null);task.getOutputMaterialBatches().clear();
        task.getOutputMaterialCodes().clear();task.getOutputProductionNumbers().clear();task.setTargetOutputQuantity(null);
        task.setOutputBoxesPerCarton(null);task.setOutputUnitsPerBox(null);task.setOutputQuantityBasis(null);
        task.setOutputCartonsPerPallet(null);
        return response(task);
    }
    @Transactional public void delete(long id){
        ProductionTask task=get(id);
        // Preserve original movement records, including voided records and their photos.
        movements.findByProductionTaskIdOrderByMovementTimeAsc(id).forEach(m->m.setProductionTask(null));
        movements.flush();
        taskPhotoService.cleanupForTaskDeletion(id);
        tasks.delete(task);
        tasks.flush();
    }
    @Transactional public Response status(long id,ProductionTask.Status status){ProductionTask t=get(id);if(t.getStatus()==ProductionTask.Status.PREVIEW||status==ProductionTask.Status.PREVIEW)throw BusinessException.badRequest("PRODUCTION_TASK_PREVIEW_TRANSITION","任务预告只能通过开始生产转为进行中。");t.setStatus(status);return response(t);}
    public record FindingRequest(@NotNull Long productId,@NotNull Boolean found,@Size(max=255) String foundLocation) {}
    public record FindingSaveRequest(@NotEmpty List<@NotNull @Valid FindingRequest> findings) {}
    @Transactional public Response saveFindings(long id,List<FindingRequest> findings){
        ProductionTask t=get(id);
        if(t.getStatus()!=ProductionTask.Status.PREVIEW)throw BusinessException.badRequest("PRODUCTION_TASK_NOT_PREVIEW","只有任务预告可以确认找货。");
        Map<Long,FindingRequest> byProduct=new HashMap<>();
        for(FindingRequest finding:findings){
            if(byProduct.put(finding.productId(),finding)!=null)throw BusinessException.badRequest("TASK_FINDING_INVALID","找货物料不能重复。");
        }
        if(byProduct.size()!=t.getTargets().size()||t.getTargets().stream().anyMatch(target->!byProduct.containsKey(target.getProduct().canonicalId())))
            throw BusinessException.badRequest("TASK_FINDING_INVALID","任务物料已变更，请刷新后重新确认找货。");
        t.getTargets().forEach(target->{FindingRequest finding=byProduct.get(target.getProduct().canonicalId());target.setFound(finding.found());target.setFoundLocation(blank(finding.foundLocation()));});
        return response(t);
    }
    @Transactional public Response startProduction(long id){
        ProductionTask t=get(id);
        if(t.getStatus()!=ProductionTask.Status.PREVIEW)throw BusinessException.badRequest("PRODUCTION_TASK_NOT_PREVIEW","只有任务预告可以开始生产。");
        if(t.getTargets().isEmpty()||t.getTargets().stream().anyMatch(target->!target.isFound()))
            throw BusinessException.badRequest("TASK_MATERIALS_NOT_FOUND","请先在任务预告详情中确认全部物料已找到，再开始生产。");
        t.setStatus(ProductionTask.Status.IN_PROGRESS);return response(t);
    }
    @Transactional(readOnly=true)
    public List<LinkOption> linkable(List<Long> productIds,MovementEnums.Direction direction,boolean returned){
        Set<Long> selected=new HashSet<>(productIds);
        if(selected.isEmpty()||selected.contains(null))return List.of();
        return tasks.search(null).stream().filter(t->linkStatusAllowed(t,direction)&&matches(t,selected,direction,returned))
                .map(this::linkOption).toList();
    }
    @Transactional(readOnly=true)
    public List<Long> productChoices(MovementEnums.Direction direction){
        return tasks.search(ProductionTask.Status.IN_PROGRESS).stream().flatMap(task->{
            if(direction==MovementEnums.Direction.PRODUCTION_TO_WAREHOUSE)
                return task.getOutputProduct()==null?java.util.stream.Stream.<Long>empty():java.util.stream.Stream.of(task.getOutputProduct().canonicalId());
            return task.getTargets().stream().map(target->target.getProduct()).filter(product->product.getMovementDirection()==ProductUsage.WAREHOUSE_TO_PRODUCTION).map(Product::canonicalId);
        }).distinct().toList();
    }
    private LinkOption linkOption(ProductionTask task){
        return new LinkOption(task.getId(),task.displayName(),task.getBatchNo(),task.getProductBatch(),task.getStatus(),task.displayName(),
                task.getOutputProduct()==null?null:task.getOutputProduct().canonicalId(),task.getOutputBoxesPerCarton(),task.getOutputUnitsPerBox(),
                task.getOutputQuantityBasis(),task.outputCartonUnits(),task.getOutputCartonsPerPallet(),task.getPrimaryMaterial()==null?null:task.getPrimaryMaterial().getBaseUnit(),task.getNextPalletNo(),task.getTargets().stream().map(target->new SelectionResponse(target.getProduct().canonicalId(),List.copyOf(target.getMaterialBatches()),List.copyOf(target.getMaterialCodes()),List.copyOf(target.getProductionNumbers()))).toList(),
                task.getOutputProduct()==null?null:new SelectionResponse(task.getOutputProduct().canonicalId(),List.copyOf(task.getOutputMaterialBatches()),List.copyOf(task.getOutputMaterialCodes()),List.copyOf(task.getOutputProductionNumbers())));
    }
    @Transactional
    public int allocatePalletRange(long taskId,int count,Integer requestedStart){
        if(count<1)throw BusinessException.badRequest("PALLET_COUNT_INVALID","托数必须大于零。");
        ProductionTask task=tasks.findByIdForUpdate(taskId).orElseThrow(()->BusinessException.notFound("PRODUCTION_TASK_NOT_FOUND","找不到该生产任务。"));
        int next=task.getNextPalletNo();
        int start=requestedStart==null?next:requestedStart;
        if(start<next)throw BusinessException.badRequest("PALLET_NO_ALREADY_USED","PALLET NO 已被使用，请留空自动分配或填写下一个编号。");
        try{task.setNextPalletNo(Math.addExact(start,count));}
        catch(ArithmeticException ex){throw BusinessException.badRequest("PALLET_RANGE_OVERFLOW","托盘编号超出可保存范围。");}
        return start;
    }
    @Transactional(readOnly=true)
    public ProductionTask getLinkable(long id,List<Long> productIds,MovementEnums.Direction direction,boolean returned){
        ProductionTask t=get(id);
        if(!linkStatusAllowed(t,direction))
            throw BusinessException.badRequest("PRODUCTION_TASK_CLOSED","该生产任务已结束，不能新增发料。");
        if(!matches(t,new HashSet<>(productIds),direction,returned))
            throw BusinessException.badRequest("PRODUCTION_TASK_PRODUCT_MISMATCH","所选产品与任务不匹配，请选择需要这些物料的任务；成品回仓须先设置任务的成品产品。");
        return t;
    }
    @Transactional(readOnly=true)
    public List<LinkOption> linkableBatches(LinkRequest r){
        if(r.items()==null||r.items().isEmpty())return List.of();
        return tasks.search(null).stream().filter(t->linkStatusAllowed(t,r.direction())&&matchesBatches(t,r.items(),r.direction(),r.returnMovement()))
                .map(this::linkOption).toList();
    }
    @Transactional(readOnly=true)
    public ProductionTask getLinkableBatches(long id,List<BatchSelection> items,MovementEnums.Direction direction,boolean returned){
        return getLinkableBatches(id,items,direction,returned,false);
    }
    public ProductionTask getLinkableBatches(long id,List<BatchSelection> items,MovementEnums.Direction direction,boolean returned,boolean completedTaskCorrection){
        ProductionTask t=get(id);
        if(!linkStatusAllowed(t,direction)&&!(completedTaskCorrection&&t.getStatus()==ProductionTask.Status.COMPLETED))throw BusinessException.badRequest("PRODUCTION_TASK_CLOSED",
                t.getStatus()==ProductionTask.Status.COMPLETED?"该生产任务已完成，不能直接关联流转记录。请从任务详情补关联。":"该生产任务已结束，不能关联流转记录。");
        if(!matchesBatches(t,items,direction,returned))throw BusinessException.badRequest("PRODUCTION_TASK_PRODUCT_MISMATCH","所选产品或物料批次与任务不匹配。");
        return t;
    }
    private boolean matchesBatches(ProductionTask t,List<BatchSelection> items,MovementEnums.Direction direction,boolean returned){
        if(items.isEmpty())return false;
        return items.stream().allMatch(i->{
            if(i.productId()==null)return false;
            Long id=products.getAny(i.productId()).canonicalId();
            if(direction==MovementEnums.Direction.PRODUCTION_TO_WAREHOUSE&&!returned)
                return t.getOutputProduct()!=null&&t.getOutputProduct().canonicalId().equals(id)
                        && (blank(i.materialCode())==null&&Objects.equals(blank(i.materialBatch()),blank(t.getProductBatch()))
                            || matchesSelection(t.getOutputMaterialBatches(),i.materialBatch())
                            && matchesSelection(t.getOutputMaterialCodes(),i.materialCode())
                            && matchesSelection(t.getOutputProductionNumbers(),i.productionNumber()));
            return t.getTargets().stream().anyMatch(x->x.getProduct().canonicalId().equals(id)&&matchesTargetSelection(x,i));
        });
    }
    private boolean matchesTargetSelection(ProductionTaskTarget target,BatchSelection item){
        return (item.materialBatch()==null||target.getMaterialBatches().isEmpty()||target.getMaterialBatches().contains(blank(item.materialBatch())==null?"":item.materialBatch()))
                && (item.materialCode()==null||target.getMaterialCodes().isEmpty()||target.getMaterialCodes().contains(item.materialCode()))
                && (item.productionNumber()==null||target.getProductionNumbers().isEmpty()||target.getProductionNumbers().contains(item.productionNumber()));
    }

    private boolean matchesSelection(Set<String> choices,String value){return blank(value)==null||choices.isEmpty()||choices.contains(value.trim());}
    private boolean linkStatusAllowed(ProductionTask t,MovementEnums.Direction direction){
        return t.getStatus()==ProductionTask.Status.PREPARING||t.getStatus()==ProductionTask.Status.IN_PROGRESS;
    }
    private boolean matches(ProductionTask t,Set<Long> selected,MovementEnums.Direction direction,boolean returned){
        if(selected.isEmpty())return false;
        if(direction==MovementEnums.Direction.PRODUCTION_TO_WAREHOUSE&&!returned)
            return t.getOutputProduct()!=null&&selected.equals(Set.of(t.getOutputProduct().canonicalId()));
        Set<Long> required=new HashSet<>();
        t.getTargets().forEach(x->required.add(x.getProduct().canonicalId()));
        return required.containsAll(selected);
    }

    private ProductionTask get(long id){return tasks.findWithProductById(id).orElseThrow(()->BusinessException.notFound("PRODUCTION_TASK_NOT_FOUND","找不到该生产任务。"));}
    private void apply(ProductionTask t,SaveRequest r,boolean editing){
        if(r.name()!=null){
            String name=r.name().trim();
            if(name.isEmpty()||name.length()>100)throw BusinessException.badRequest("TASK_NAME_INVALID","任务名称请填写 1 至 100 个字符。");
            t.setName(name);
        }
        List<TargetRequest> inputs=r.targets();
        if(inputs==null&&r.productId()!=null&&r.targetQuantity()!=null)
            inputs=List.of(new TargetRequest(r.productId(),r.targetQuantity()));
        if(inputs==null||inputs.isEmpty())throw BusinessException.badRequest("TASK_TARGET_REQUIRED","请至少添加一个目标产品。");
        Set<BatchSelection> seen=new HashSet<>();
        Map<Long,Long> quantities=new LinkedHashMap<>();
        Map<Long,TargetRequest> selections=new LinkedHashMap<>();
        for(TargetRequest input:inputs){
            if(input==null||input.productId()==null||input.targetQuantity()<=0)
                throw BusinessException.badRequest("TASK_TARGET_INVALID","每个物料须填写大于零的需求总数。");
            long productId=products.getAny(input.productId()).canonicalId();
            Product selectedProduct=products.getAny(productId);
            validateSelection(input.materialBatches(),selectedProduct.availableBatches(),"物料批次");
            validateSelection(input.materialCodes(),selectedProduct.availableMaterialCodes(),"物料编码");
            validateSelection(input.productionNumbers(),selectedProduct.canonical().getProductionNumbers(),"生产编号");
            if(!seen.add(new BatchSelection(productId,input.materialBatch())))throw BusinessException.badRequest("TASK_TARGET_DUPLICATE","同一物料请合计填写，不要重复添加。");
            try { quantities.merge(productId,input.targetQuantity(),Math::addExact); }
            catch(ArithmeticException ex){throw BusinessException.badRequest("TASK_QUANTITY_OVERFLOW","需求数量超出范围。");}
            selections.put(productId,input);
        }
        List<ProductionTaskTarget> updated=new ArrayList<>();
        for(var input:quantities.entrySet()){
            var candidates=t.getTargets().stream().filter(x->x.getProduct().canonicalId().equals(input.getKey())).toList();
            ProductionTaskTarget target=candidates.stream().filter(x->x.getProduct().getId().equals(input.getKey())&&blank(x.getMaterialBatch())==null).findFirst().orElse(candidates.isEmpty()?null:candidates.getFirst());
            Product product=products.getForMovement(input.getKey(),ProductUsage.WAREHOUSE_TO_PRODUCTION,editing&&target!=null);
            if(target==null){target=new ProductionTaskTarget();target.setTask(t);}
            target.setProduct(product);target.setMaterialBatch("");target.setTargetQuantity(input.getValue());target.setSortOrder(updated.size());updated.add(target);
            TargetRequest selected=selections.get(input.getKey());
            target.getMaterialBatches().clear();if(selected.materialBatches()!=null)selected.materialBatches().stream().filter(Objects::nonNull).map(String::trim).filter(s->!s.isEmpty()).forEach(target.getMaterialBatches()::add);
            target.getMaterialCodes().clear();if(selected.materialCodes()!=null)selected.materialCodes().stream().filter(Objects::nonNull).map(String::trim).filter(s->!s.isEmpty()).forEach(target.getMaterialCodes()::add);
            target.getProductionNumbers().clear();if(selected.productionNumbers()!=null)selected.productionNumbers().stream().filter(Objects::nonNull).map(String::trim).filter(s->!s.isEmpty()).forEach(target.getProductionNumbers()::add);
        }
        boolean configured=r.outputBoxesPerCarton()!=null||r.outputUnitsPerBox()!=null||r.outputQuantityBasis()!=null;
        if(configured&&(r.outputProductId()==null||r.outputBoxesPerCarton()==null||r.outputBoxesPerCarton()<=0||r.outputUnitsPerBox()==null||r.outputUnitsPerBox()<=0||r.outputQuantityBasis()==null))
            throw BusinessException.badRequest("TASK_PACKAGING_REQUIRED","请填写成品、每箱盒数、每盒数量及入库计量口径。");
        Long primaryId=r.primaryMaterialProductId();
        if(primaryId==null&&t.getPrimaryMaterial()!=null)primaryId=t.getPrimaryMaterial().canonicalId();
        if(primaryId==null&&t.getStatus()!=ProductionTask.Status.COMPLETED)primaryId=updated.getFirst().getProduct().canonicalId();
        Product primary=primaryId==null?null:products.getAny(primaryId).canonical();
        if(r.outputCartonsPerPallet()!=null&&(!configured||r.outputCartonsPerPallet()<=0))
            throw BusinessException.badRequest("TASK_PALLET_INVALID","请先配置成品箱规，每托盘箱数必须为正整数。");
        if(primary!=null&&(primary.isQuantityUnknown()||updated.stream().noneMatch(x->x.getProduct().canonicalId().equals(primary.getId()))))
            throw BusinessException.badRequest("TASK_PRIMARY_INVALID","主料必须是本任务所需物料之一，且有明确计量单位。");
        try {if(configured&&r.outputQuantityBasis()==ProductionTask.OutputQuantityBasis.UNIT)Math.multiplyExact(r.outputBoxesPerCarton(),r.outputUnitsPerBox());}
        catch(ArithmeticException ex){throw BusinessException.badRequest("TASK_PACKAGING_OVERFLOW","每箱数量超出可保存范围。");}
        Long plannedOutput=r.targetOutputQuantity();
        if(configured&&plannedOutput==null){
            long primaryTarget=quantities.get(primary.getId());
            plannedOutput=r.outputQuantityBasis()==ProductionTask.OutputQuantityBasis.UNIT?primaryTarget:primaryTarget/r.outputUnitsPerBox()+(primaryTarget%r.outputUnitsPerBox()==0?0:1);
        }
        if((r.outputProductId()==null)!=(plannedOutput==null)||
                (plannedOutput!=null&&plannedOutput<=0))
            throw BusinessException.badRequest("TASK_OUTPUT_INVALID","请同时填写成品产品及大于零的计划产量。");
        // Keep the output identity stable once receipts or daily reports refer to it.
        boolean outputChanged=!Objects.equals(t.getOutputProduct()==null?null:t.getOutputProduct().canonicalId(),r.outputProductId())||
                t.getOutputBoxesPerCarton()!=null&&(!Objects.equals(t.getOutputBoxesPerCarton(),r.outputBoxesPerCarton())||
                !Objects.equals(t.getOutputUnitsPerBox(),r.outputUnitsPerBox())||t.getOutputQuantityBasis()!=r.outputQuantityBasis()||
                !Objects.equals(t.getPrimaryMaterial()==null?null:t.getPrimaryMaterial().canonicalId(),primary==null?null:primary.getId()));
        boolean hasFinishedHistory=editing&&t.getOutputProduct()!=null&&(dailyReports.existsByTaskId(t.getId())||
                movements.findByProductionTaskIdOrderByMovementTimeAsc(t.getId()).stream().anyMatch(m->
                    m.getDirection()==MovementEnums.Direction.PRODUCTION_TO_WAREHOUSE&&!m.isReturnMovement()&&
                    m.getItems().stream().anyMatch(i->i.getProduct().canonicalId().equals(t.getOutputProduct().canonicalId()))));
        if(editing&&t.getOutputProduct()!=null&&outputChanged&&hasFinishedHistory)
            throw BusinessException.badRequest("TASK_OUTPUT_IN_USE","已有成品回仓记录或生产日报，不能更换成品、包装换算或主料，请新建任务。");
        Product output=r.outputProductId()==null?null:products.getForMovement(r.outputProductId(),ProductUsage.PRODUCTION_TO_WAREHOUSE,
                editing&&t.getOutputProduct()!=null&&t.getOutputProduct().canonicalId().equals(r.outputProductId()));
        if(output!=null&&output.isQuantityUnknown())throw BusinessException.badRequest("TASK_OUTPUT_UNIT_REQUIRED","成品产品须设置明确的数量单位。");
        if(output!=null){
            var outputBatches=new java.util.HashSet<>(output.availableBatches());
            outputBatches.addAll(output.canonical().getProductionNumbers());
            validateSelection(r.outputMaterialBatches(),outputBatches,"BATCH");
            validateSelection(r.outputMaterialCodes(),output.availableMaterialCodes(),"物料编码");
            validateSelection(r.outputProductionNumbers(),output.canonical().getProductionNumbers(),"生产编号");
        }
        boolean sameOutput=output!=null&&t.getOutputProduct()!=null&&output.canonicalId().equals(t.getOutputProduct().canonicalId());
        replaceSelection(t.getOutputMaterialBatches(),output==null?List.of():r.outputMaterialBatches(),sameOutput);
        replaceSelection(t.getOutputMaterialCodes(),output==null?List.of():r.outputMaterialCodes(),sameOutput);
        replaceSelection(t.getOutputProductionNumbers(),output==null?List.of():r.outputProductionNumbers(),sameOutput);
        t.setOutputProduct(output);t.setTargetOutputQuantity(plannedOutput);t.setOutputMaterialBatch(null);
        t.setOutputBoxesPerCarton(r.outputBoxesPerCarton());t.setOutputUnitsPerBox(r.outputUnitsPerBox());
        t.setOutputQuantityBasis(r.outputQuantityBasis());t.setPrimaryMaterial(primary);
        t.setOutputCartonsPerPallet(r.outputCartonsPerPallet());
        t.setPrimaryCartonsPerPallet(r.primaryCartonsPerPallet());
        // Legacy ratio columns remain in V21 for data compatibility but are no longer used.
        t.getTargets().clear();t.getTargets().addAll(updated);
        // Keep the original columns aligned with the first target for compatibility.
        t.setProduct(updated.getFirst().getProduct());t.setTargetQuantity(updated.getFirst().getTargetQuantity());
        t.setPlannedDate(r.plannedDate());
        if(!editing || r.batchNo()!=null)t.setBatchNo(blank(r.batchNo()));
        t.setRemarks(blank(r.remarks()));
        t.setOrderNo(blank(r.orderNo()));t.setFeishuNo(blank(r.feishuNo()));t.setPlannedQuantity(r.plannedQuantity());t.setProductBatch(blank(r.productBatch()));
    }
    private void replaceSelection(Set<String> destination,List<String> selected,boolean preserveMissing){
        if(selected==null&&preserveMissing)return;
        destination.clear();
        if(selected!=null)selected.stream().filter(Objects::nonNull).map(String::trim).filter(value->!value.isEmpty()).forEach(destination::add);
    }
    private void validateSelection(List<String> selected,Set<String> available,String label){
        if(selected==null)return;
        if(selected.size()>100||selected.stream().filter(Objects::nonNull).map(String::trim).anyMatch(value->!value.isEmpty()&&!available.contains(value)))
            throw BusinessException.badRequest("TASK_TARGET_SELECTION_INVALID","所选"+label+"不属于该物料，请刷新后重试。");
    }
    private Response response(ProductionTask t){
        return response(t,taskPhotos.findByTaskIdOrderByCreatedAtAsc(t.getId()).stream().map(this::photoResponse).toList());
    }
    private Response response(ProductionTask t,List<PhotoResponse> taskPhotoResponses){
        List<Movement> rows=movements.findByProductionTaskIdOrderByMovementTimeAsc(t.getId());
        long received=0;int unknownOutput=0;
        for(Movement m:rows){
            if(m.getStatus()!=MovementEnums.Status.ACTIVE||m.getDirection()!=MovementEnums.Direction.PRODUCTION_TO_WAREHOUSE||m.isReturnMovement()||t.getOutputProduct()==null)continue;
            for(MovementItem i:m.getItems())if(i.getProduct().canonicalId().equals(t.getOutputProduct().canonicalId())){
                if(i.isQuantityUnknown()||i.getTotalUnits()==null)unknownOutput++;
                else received=Math.addExact(received,i.getTotalUnits());
            }
        }
        final long outputReceived=received;
        Map<Long,List<ProductionTaskTarget>> grouped=new LinkedHashMap<>();
        t.getTargets().forEach(x->grouped.computeIfAbsent(x.getProduct().canonicalId(),ignored->new ArrayList<>()).add(x));
        List<TargetResponse> baseTargets=grouped.entrySet().stream().map(entry->{
            Product p=entry.getValue().getFirst().getProduct().canonical();
            long required=entry.getValue().stream().mapToLong(ProductionTaskTarget::getTargetQuantity).reduce(0L,Math::addExact);
            Map<BatchSelectionKey,long[]> batches=new LinkedHashMap<>();
            long issued=0,returned=0;int unknown=0;
            for(Movement movement:rows){
                if(movement.getStatus()!=MovementEnums.Status.ACTIVE)continue;
                boolean issue=movement.getDirection()==MovementEnums.Direction.WAREHOUSE_TO_PRODUCTION;
                boolean isReturn=movement.getDirection()==MovementEnums.Direction.PRODUCTION_TO_WAREHOUSE&&movement.isReturnMovement();
                if(!issue&&!isReturn)continue;
                for(MovementItem item:movement.getItems())if(item.getProduct().canonicalId().equals(p.getId())&&matchesTargetSelection(entry.getValue().getFirst(),new BatchSelection(p.getId(),item.effectiveMaterialBatch(),item.getBatchNo(),item.getProductionNumber()))){
                    long[] batch=batches.computeIfAbsent(new BatchSelectionKey(item.effectiveMaterialBatch(),item.getSubBatch()),ignored->new long[3]);
                    if(item.getTotalUnits()==null||item.isQuantityUnknown()){unknown++;batch[2]++;}
                    else if(issue){issued=Math.addExact(issued,item.getTotalUnits());batch[0]=Math.addExact(batch[0],item.getTotalUnits());}
                    else{ returned=Math.addExact(returned,item.getTotalUnits());batch[1]=Math.addExact(batch[1],item.getTotalUnits());}
                }
            }
            long completed=issued-returned;
            boolean material=p.getMovementDirection()==ProductUsage.WAREHOUSE_TO_PRODUCTION;
            ProductionTaskTarget config=entry.getValue().getFirst();
            return new TargetResponse(p.getId(),p.getName(),p.getMaterialCode(),p.getBaseUnit(),required,p.availableCartonSpecs().stream().findFirst().orElse(null),completed,
                    material?(int)Math.max(0,Math.min(100,completed*100.0/required)):0,
                    issued,returned,Math.max(0,required-completed),unknown,material,t.getOutputProduct()==null||!material?null:BigDecimal.valueOf(outputReceived).multiply(BigDecimal.valueOf(required))
                            .divide(BigDecimal.valueOf(t.getTargetOutputQuantity()),6,RoundingMode.HALF_UP),null,null,null,
                    batches.entrySet().stream().map(e->new BatchResponse(e.getKey().batch(),e.getKey().subBatch(),e.getValue()[0],e.getValue()[1],e.getValue()[0]-e.getValue()[1],(int)e.getValue()[2])).toList(),
                    config.isFound(),config.getFoundLocation(),config.getMaterialBatches().stream().toList(),config.getMaterialCodes().stream().toList(),config.getProductionNumbers().stream().toList());
        }).toList();
        List<TargetResponse> targets;
        List<TargetResponse> materialTargets=baseTargets.stream().filter(TargetResponse::materialTarget).toList();
        boolean canCalculateReturns=!materialTargets.isEmpty() && materialTargets.stream().allMatch(x->x.unknownQuantityCount()==0&&x.completedQuantity()>=0&&x.targetQuantity()>0);
        BigDecimal capacityRatio=canCalculateReturns?materialTargets.stream().map(x->BigDecimal.valueOf(x.completedQuantity()).divide(BigDecimal.valueOf(x.targetQuantity()),12,RoundingMode.DOWN)).min(BigDecimal::compareTo).orElse(BigDecimal.ZERO):null;
        targets=baseTargets.stream().map(target->{
            if(!target.materialTarget()||capacityRatio==null)return target;
            BigDecimal theoreticalUsed=BigDecimal.valueOf(target.targetQuantity()).multiply(capacityRatio).setScale(6,RoundingMode.HALF_UP).stripTrailingZeros();
            BigDecimal theoreticalReturn=BigDecimal.valueOf(target.issuedQuantity()).subtract(theoreticalUsed).max(BigDecimal.ZERO).setScale(0,RoundingMode.HALF_UP);
            return new TargetResponse(target.productId(),target.productName(),target.materialCode(),target.baseUnit(),target.targetQuantity(),target.shortageCartonSize(),target.completedQuantity(),target.progressPercent(),target.issuedQuantity(),target.returnedQuantity(),target.shortageQuantity(),target.unknownQuantityCount(),target.materialTarget(),target.estimatedUsedQuantity(),theoreticalUsed,theoreticalReturn,target.materialBatch(),target.batches(),target.found(),target.foundLocation(),target.materialBatches(),target.materialCodes(),target.productionNumbers());
        }).toList();
        TargetResponse primary=t.getPrimaryMaterial()==null?null:targets.stream().filter(x->x.productId().equals(t.getPrimaryMaterial().canonicalId())).findFirst().orElse(null);
        BigDecimal produced=t.getOutputQuantityBasis()==null?null:BigDecimal.valueOf(received).multiply(BigDecimal.valueOf(t.getOutputQuantityBasis()==ProductionTask.OutputQuantityBasis.BOX?t.getOutputUnitsPerBox():1));
        BigDecimal boxes=produced==null?null:produced.divide(BigDecimal.valueOf(t.getOutputUnitsPerBox()),6,RoundingMode.HALF_UP);
        boolean ratesKnown=produced!=null&&primary!=null&&primary.completedQuantity()>0&&primary.unknownQuantityCount()==0&&unknownOutput==0;
        BigDecimal productionPercent=ratesKnown?produced.multiply(BigDecimal.valueOf(100)).divide(BigDecimal.valueOf(primary.completedQuantity()),2,RoundingMode.HALF_UP).min(BigDecimal.valueOf(100)):null;
        BigDecimal lossPercent=ratesKnown?BigDecimal.valueOf(100).subtract(productionPercent).max(BigDecimal.ZERO):null;
        OutputResponse output=t.getOutputProduct()==null?null:new OutputResponse(t.getOutputProduct().canonicalId(),t.getOutputProduct().getName(),
                t.getOutputProduct().getMaterialCode(),t.getOutputProduct().getBaseUnit(),t.getTargetOutputQuantity(),received,
                (int)Math.min(100,received*100.0/t.getTargetOutputQuantity()),unknownOutput,null,
                t.getOutputBoxesPerCarton(),t.getOutputUnitsPerBox(),t.getOutputQuantityBasis(),primary==null?null:primary.productId(),primary==null?null:primary.productName(),primary==null?null:primary.baseUnit(),primary==null?null:primary.completedQuantity(),
                produced,boxes,productionPercent,lossPercent,t.getStatus()!=ProductionTask.Status.COMPLETED,
                t.getOutputCartonsPerPallet(),List.copyOf(t.getOutputMaterialBatches()),List.copyOf(t.getOutputMaterialCodes()),List.copyOf(t.getOutputProductionNumbers()));
        // Material readiness is independent of finished-goods receipts and production status.
        int progress=(int)targets.stream().mapToDouble(target->target.materialTarget()?Math.max(0,Math.min(100,target.completedQuantity()*100.0/target.targetQuantity())):0).average().orElse(0);
        long completed=targets.isEmpty()?0:targets.getFirst().completedQuantity();
        int issues=(int)rows.stream().filter(m->m.getItems().stream().anyMatch(i->!i.getIssues().isEmpty())).count();
        int returns=(int)rows.stream().filter(Movement::isReturnMovement).count();
        List<MovementResponse> linked=rows.stream().map(m->new MovementResponse(m.getId(),m.getRecordNo(),m.getDirection(),m.isReturnMovement(),m.getMovementTime(),m.getTotalCartons(),m.getItems().stream().map(MovementItem::getTotalUnits).filter(Objects::nonNull).mapToLong(Long::longValue).sum(),m.getItems().stream().map(MovementItem::getProductNameSnapshot).distinct().toList(),m.getStatus(),(int)m.getItems().stream().filter(i->i.isQuantityUnknown()||i.getTotalUnits()==null).count(),m.getItems().stream().map(MovementItem::getBaseUnitSnapshot).distinct().count()==1?m.getItems().getFirst().getBaseUnitSnapshot():null,movementMaterials(m))).toList();
        ZoneId businessZone=ZoneId.of(zone);
        LocalDate start=rows.stream().filter(m->m.getStatus()==MovementEnums.Status.ACTIVE&&m.getDirection()==MovementEnums.Direction.WAREHOUSE_TO_PRODUCTION)
                .map(m->m.getMovementTime().atZone(businessZone).toLocalDate()).min(LocalDate::compareTo).orElse(null);
        LocalDate end=t.getStatus()==ProductionTask.Status.COMPLETED?rows.stream().filter(m->m.getStatus()==MovementEnums.Status.ACTIVE&&m.getDirection()==MovementEnums.Direction.PRODUCTION_TO_WAREHOUSE&&!m.isReturnMovement())
                .map(m->m.getMovementTime().atZone(businessZone).toLocalDate()).max(LocalDate::compareTo).orElse(null):null;
        return new Response(t.getId(),t.getProduct().canonicalId(),t.displayName(),t.getProduct().getBaseUnit(),t.getTargetQuantity(),t.getPlannedDate(),t.getBatchNo(),t.getStatus(),t.getRemarks(),completed,progress,issues,returns,linked,t.getCreatedAt(),t.getUpdatedAt(),targets,output,t.displayName(),FinishedReceiptForecast.calculate(t,targets,primary,received,unknownOutput),t.getOrderNo(),t.getFeishuNo(),t.getPlannedQuantity(),t.getProductBatch(),start,end,taskPhotoResponses,
                primary==null?null:primary.productId(),primary==null?null:primary.productName(),primary==null?null:primary.baseUnit(),t.getPrimaryCartonsPerPallet());
    }
    private PhotoResponse photoResponse(ProductionTaskPhoto photo){
        long taskId=photo.getTask().getId();
        return new PhotoResponse(photo.getId(),"/api/production-tasks/"+taskId+"/photos/"+photo.getId()+"/content",photo.getOriginalName(),photo.getMimeType(),photo.getFileSize(),photo.getWidth(),photo.getHeight(),photo.getCreatedAt());
    }
    private List<MovementMaterialResponse> movementMaterials(Movement movement){
        return movement.getItems().stream().collect(java.util.stream.Collectors.groupingBy(i->i.getProduct().canonicalId(),LinkedHashMap::new,java.util.stream.Collectors.toList()))
            .values().stream().flatMap(productItems->MaterialQuantity.group(productItems).values().stream()).map(items->{
                MovementItem first=items.getFirst();
                MaterialQuantity totals=MaterialQuantity.of(items);
                return new MovementMaterialResponse(first.getProduct().canonicalId(),first.getProductNameSnapshot(),first.getBatchNo(),first.effectiveMaterialBatch(),first.getSubBatch(),first.getBaseUnitSnapshot(),totals.totalCartons(),totals.totalQuantity(),totals.unknownItemCount(),totals.looseUnits(),totals.packaging(),movement.getDirection()==MovementEnums.Direction.PRODUCTION_TO_WAREHOUSE&&!movement.isReturnMovement()?totals.totalBoxes():null);
            }).toList();
    }
    private record BatchSelectionKey(String batch,String subBatch) {}
    private String blank(String value){return value==null||value.isBlank()?null:value.trim();}
}
