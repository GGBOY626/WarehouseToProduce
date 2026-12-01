package nz.co.warehouse.production;

import nz.co.warehouse.movement.*;
import nz.co.warehouse.person.*;
import nz.co.warehouse.product.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;
import java.time.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest(properties={
    "spring.datasource.url=jdbc:h2:mem:warehouse;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver","spring.jpa.hibernate.ddl-auto=create-drop","spring.flyway.enabled=false"
})
@org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
@Sql(statements="CREATE TABLE IF NOT EXISTS movement_daily_sequence (sequence_date DATE PRIMARY KEY, next_value INT NOT NULL)")
class TaskYieldIntegrationTest {
    @Autowired ProductionTaskService tasks;
    @Autowired ProductionDailyReportService dailyReports;
    @Autowired MovementService movements;
    @Autowired ProductService products;
    @Autowired PersonService persons;
    @Autowired JdbcTemplate jdbc;
    @Autowired org.springframework.test.web.servlet.MockMvc mvc;
    Long raw,inner,output,person;
    // Legacy VOID rows still exist even though the public operation is now delete.
    private void historicalVoid(long id,String reason){
        jdbc.update("UPDATE movement SET status='VOID', void_reason=? WHERE id=?",reason,id);
    }
    @BeforeEach void setup(){
        raw=product(ProductUsage.WAREHOUSE_TO_PRODUCTION,"条");inner=product(ProductUsage.WAREHOUSE_TO_PRODUCTION,"个");
        output=product(ProductUsage.PRODUCTION_TO_WAREHOUSE,"盒");
        person=persons.create(new PersonDtos.Request("Yield-"+UUID.randomUUID(),null)).id();
    }
    Long product(ProductUsage direction,String unit){
        String name="Yield-"+UUID.randomUUID();
        return products.create(new ProductDtos.Request(name,name,null,direction,null,unit,false,List.of(),List.of("22677","22678"))).id();
    }
    ProductionTaskService.SaveRequest plan(long quantity,int units,ProductionTask.OutputQuantityBasis basis){
        return new ProductionTaskService.SaveRequest(null,null,LocalDate.now(),"TASK-LOT",null,
            List.of(new ProductionTaskService.TargetRequest(raw,quantity),new ProductionTaskService.TargetRequest(inner,5000)),output,null,"Yield task",null,28,units,basis,raw);
    }
    @Test void defaultsPrimaryToFirstMaterialAndKeepsItWhenOutputIsUnlinked(){
        var request=new ProductionTaskService.SaveRequest(null,null,LocalDate.now(),"TASK-LOT",null,
            List.of(new ProductionTaskService.TargetRequest(raw,20000),new ProductionTaskService.TargetRequest(inner,5000)),output,null,"Yield task",null,28,1,ProductionTask.OutputQuantityBasis.UNIT,null);
        var task=tasks.create(request);
        assertThat(task.primaryMaterialProductId()).isEqualTo(raw);
        assertThat(tasks.unlinkOutput(task.id()).primaryMaterialProductId()).isEqualTo(raw);
    }
    @Test void primaryMaterialPalletSettingCanBeSavedWithoutOutputPackaging(){
        var request=new ProductionTaskService.SaveRequest(null,null,LocalDate.now(),"PRIMARY-PALLET",null,
            List.of(new ProductionTaskService.TargetRequest(raw,20000),new ProductionTaskService.TargetRequest(inner,5000)),null,null,"Primary pallet task",null,null,null,null,raw,40);
        var task=tasks.create(request);
        assertThat(task.primaryMaterialProductId()).isEqualTo(raw);
        assertThat(task.primaryCartonsPerPallet()).isEqualTo(40);

        var edited=tasks.update(task.id(),new ProductionTaskService.SaveRequest(null,null,task.plannedDate(),task.batchNo(),task.remarks(),task.targets().stream()
            .map(target->new ProductionTaskService.TargetRequest(target.productId(),target.targetQuantity())).toList(),null,null,task.name(),null,null,null,null,raw,40));
        assertThat(edited.primaryCartonsPerPallet()).isEqualTo(40);
    }
    @Test void primaryCartonPalletProgressShowsCompletedAndCurrentPalletInTaskAndRecordList(){
        String suffix=UUID.randomUUID().toString();
        long palletMaterial=products.create(new ProductDtos.Request("Pallet-"+suffix,"PALLET-"+suffix,null,null,ProductUsage.WAREHOUSE_TO_PRODUCTION,1000,"个",false,List.of(1000),List.of(),List.of(),List.of(),List.of())).id();
        var task=tasks.create(new ProductionTaskService.SaveRequest(null,null,LocalDate.now(),"PALLET-TASK",null,
            List.of(new ProductionTaskService.TargetRequest(palletMaterial,500000),new ProductionTaskService.TargetRequest(inner,5000)),null,null,"Pallet task",null,null,null,null,palletMaterial,40));
        var issue=movement(task.id(),palletMaterial,"PALLET-BATCH",370,0,null,0,1000,false);
        var detail=tasks.detail(task.id());
        assertThat(detail.primaryCartonsPerPallet()).isEqualTo(40);
        var row=movements.search(LocalDate.now().minusDays(1),LocalDate.now().plusDays(1),MovementEnums.Direction.WAREHOUSE_TO_PRODUCTION,null,null,null,"PALLET-BATCH",0,20).content().stream().filter(x->x.id().equals(issue.id())).findFirst().orElseThrow();
        assertThat(row.primaryPalletProgress()).isEqualTo("已发往车间 9 托，现在是第 10 托");
    }
    MovementDtos.DetailResponse move(Long task,Long product,String batch,long quantity,boolean returned){
        return movement(task,product,batch,0,0,null,quantity,null,returned);
    }
    MovementDtos.DetailResponse movement(Long task,Long product,String batch,int full,int tails,Long tailQuantity,long loose,Integer units,boolean returned){
        var direction=returned||product.equals(output)?MovementEnums.Direction.PRODUCTION_TO_WAREHOUSE:MovementEnums.Direction.WAREHOUSE_TO_PRODUCTION;
        return movements.create(new MovementDtos.SaveRequest(UUID.randomUUID().toString(),direction,Instant.now(),person,person,null,returned,task,null,
            List.of(new MovementDtos.ItemRequest(product,"CODE",full,loose,null,false,null,List.of(),units,tails,tailQuantity,null,null,batch))));
    }
    @Test void quickLinkPreservesRecordAndUpdatesTaskAndList(){
        var task=tasks.create(plan(20000,1,ProductionTask.OutputQuantityBasis.UNIT));
        var record=movements.detail(move(null,raw,"22677",1200,false).id());
        var linked=movements.linkTask(record.id(),task.id());
        assertThat(linked.productionTaskId()).isEqualTo(task.id());
        assertThat(linked.items()).isEqualTo(record.items());
        assertThat(linked.movementTime()).isEqualTo(record.movementTime());
        assertThat(tasks.detail(task.id()).targets().getFirst().issuedQuantity()).isEqualTo(1200);
        assertThat(movements.search(LocalDate.now().minusDays(1),LocalDate.now().plusDays(1),null,null,null,null,"",0,100).content())
            .filteredOn(row->row.id().equals(record.id())).singleElement()
            .satisfies(row->{assertThat(row.productionTaskId()).isEqualTo(task.id());assertThat(row.productionTaskName()).isEqualTo(task.name());});
        assertThatThrownBy(()->movements.linkTask(record.id(),task.id())).hasMessageContaining("已关联");
        var voided=move(null,raw,"22677",100,false);
        historicalVoid(voided.id(),"test");
        assertThatThrownBy(()->movements.linkTask(voided.id(),task.id()));
    }
    @Test void outputCanBeUnlinkedAfterMaterialMovementsButNotAfterFinishedReceipt(){
        var task=tasks.create(plan(20000,1,ProductionTask.OutputQuantityBasis.UNIT));
        move(task.id(),raw,"22677",1200,false);
        var unlinked=tasks.unlinkOutput(task.id());
        assertThat(unlinked.output()).isNull();

        var receivedTask=tasks.create(plan(20000,1,ProductionTask.OutputQuantityBasis.UNIT));
        movement(receivedTask.id(),output,"22677",0,0,null,1000,null,false);
        assertThatThrownBy(()->tasks.unlinkOutput(receivedTask.id())).hasMessageContaining("已有车间到仓库的入库记录");
        assertThat(tasks.detail(receivedTask.id()).output()).isNotNull();
    }
    @Test void dailyReportStoresExactGroupCartonsAndUpdatesOneEntryPerTaskAndDate() throws Exception {
        var task=tasks.create(plan(20000,1,ProductionTask.OutputQuantityBasis.UNIT));
        var date=LocalDate.of(2026,11,18);
        var first=dailyReports.save(task.id(),new ProductionDailyReportService.SaveRequest(date,3L,5L));
        assertThat(first.productName()).isEqualTo(task.output().productName());
        assertThat(first.totalCartons()).isEqualTo(8L);
        var corrected=dailyReports.save(task.id(),new ProductionDailyReportService.SaveRequest(date,2L,0L));
        assertThat(corrected.id()).isEqualTo(first.id());
        assertThat(corrected.groupACartons()).isEqualTo(2L);
        assertThat(corrected.groupBCartons()).isZero();
        dailyReports.save(task.id(),new ProductionDailyReportService.SaveRequest(date.plusDays(1),1L,4L));
        assertThat(dailyReports.list(task.id())).extracting(ProductionDailyReportService.Response::reportDate)
            .containsExactly(date.plusDays(1),date);

        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/production-tasks/"+task.id()+"/daily-reports")
                .contentType("application/json").content("{\"reportDate\":\"2026-11-18\",\"groupACartons\":-1,\"groupBCartons\":0}"))
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isUnauthorized());
        var session=new org.springframework.mock.web.MockHttpSession();
        session.setAttribute(nz.co.warehouse.auth.AuthController.AUTH_SESSION_KEY,true);
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/production-tasks/"+task.id()+"/daily-reports")
                .session(session).contentType("application/json").content("{\"reportDate\":\"2026-11-18\",\"groupACartons\":-1,\"groupBCartons\":0}"))
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isBadRequest());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/production-tasks/"+task.id()+"/daily-reports")
                .session(session).contentType("application/json").content("{\"reportDate\":\"2026-11-18\",\"groupACartons\":2,\"groupBCartons\":0}"))
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.totalCartons").value(2));

        var differentOutput=product(ProductUsage.PRODUCTION_TO_WAREHOUSE,"盒");
        var changedPlan=new ProductionTaskService.SaveRequest(null,null,task.plannedDate(),task.batchNo(),null,
            List.of(new ProductionTaskService.TargetRequest(raw,20000),new ProductionTaskService.TargetRequest(inner,5000)),
            differentOutput,task.output().targetQuantity(),task.name(),null,28,1,ProductionTask.OutputQuantityBasis.UNIT,raw);
        assertThatThrownBy(()->tasks.update(task.id(),changedPlan)).hasMessageContaining("已有成品回仓记录");
        tasks.delete(task.id());
        assertThatThrownBy(()->dailyReports.list(task.id())).hasMessageContaining("找不到该生产任务");
    }
    @Test void quickLinkEndpointRequiresLogin() throws Exception {
        var task=tasks.create(plan(20000,1,ProductionTask.OutputQuantityBasis.UNIT));
        var record=move(null,raw,"22677",1200,false);
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch("/api/movements/"+record.id()+"/production-task").param("taskId",task.id().toString()))
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isUnauthorized());
        assertThat(movements.detail(record.id()).productionTaskId()).isNull();
    }
    @Test void demandCombinesBatchesAndNewTaskStartsImmediately(){
        var task=tasks.create(plan(20000,1,ProductionTask.OutputQuantityBasis.UNIT));
        assertThat(task.status()).isEqualTo(ProductionTask.Status.IN_PROGRESS);
        move(task.id(),inner,"22677",2000,false);move(task.id(),inner,"22678",3100,false);
        var target=tasks.detail(task.id()).targets().get(1);
        assertThat(target.completedQuantity()).isEqualTo(5100);
        assertThat(target.progressPercent()).isEqualTo(100);
        assertThat(target.batches()).extracting(ProductionTaskService.BatchResponse::netQuantity).containsExactly(2000L,3100L);
    }
    @Test void previewDoesNotLinkUntilManuallyStarted(){
        var task=tasks.createPreview(plan(20000,1,ProductionTask.OutputQuantityBasis.UNIT));
        assertThat(task.status()).isEqualTo(ProductionTask.Status.PREVIEW);
        assertThat(task.targets()).allMatch(target->!target.found()&&target.foundLocation()==null);
        assertThat(tasks.linkable(List.of(raw),MovementEnums.Direction.WAREHOUSE_TO_PRODUCTION,false))
                .extracting(ProductionTaskService.LinkOption::id).doesNotContain(task.id());
        var selection=List.of(new ProductionTaskService.BatchSelection(raw,"22677"));
        assertThatThrownBy(()->tasks.getLinkableBatches(task.id(),selection,MovementEnums.Direction.WAREHOUSE_TO_PRODUCTION,false))
                .hasMessageContaining("已结束");

        assertThatThrownBy(()->tasks.startProduction(task.id())).hasMessageContaining("全部物料");
        tasks.saveFindings(task.id(),task.targets().stream().map(target->new ProductionTaskService.FindingRequest(target.productId(),true,null)).toList());
        var started=tasks.startProduction(task.id());
        assertThat(started.status()).isEqualTo(ProductionTask.Status.IN_PROGRESS);
        assertThat(started.targets()).allMatch(ProductionTaskService.TargetResponse::found);
        assertThat(tasks.getLinkableBatches(task.id(),selection,MovementEnums.Direction.WAREHOUSE_TO_PRODUCTION,false).getId())
                .isEqualTo(task.id());
        assertThatThrownBy(()->tasks.startProduction(task.id())).hasMessageContaining("任务预告");
    }
    @Test void previewRequiresSavedFindingConfirmationForEveryMaterial(){
        Long third=product(ProductUsage.WAREHOUSE_TO_PRODUCTION,"个");
        var request=new ProductionTaskService.SaveRequest(null,null,LocalDate.now(),null,null,List.of(
                new ProductionTaskService.TargetRequest(raw,100,null,true,"A 区"),
                new ProductionTaskService.TargetRequest(inner,200,null,true,null),
                new ProductionTaskService.TargetRequest(third,300,null,true,null)));
        var task=tasks.createPreview(request);
        assertThat(task.targets()).allMatch(target->!target.found()&&target.foundLocation()==null);
        tasks.update(task.id(),request);
        assertThat(tasks.detail(task.id()).targets()).allMatch(target->!target.found());
        assertThatThrownBy(()->tasks.startProduction(task.id())).hasMessageContaining("全部物料");
        tasks.saveFindings(task.id(),List.of(
                new ProductionTaskService.FindingRequest(raw,true,"  A 区 3 号架  "),
                new ProductionTaskService.FindingRequest(inner,true,null),
                new ProductionTaskService.FindingRequest(third,false,"待核对 B 区")));
        assertThatThrownBy(()->tasks.startProduction(task.id())).hasMessageContaining("全部物料");
        assertThat(tasks.detail(task.id()).status()).isEqualTo(ProductionTask.Status.PREVIEW);
        assertThat(jdbc.queryForObject("SELECT found_location FROM production_task_target WHERE production_task_id=? AND product_id=?",String.class,task.id(),raw)).isEqualTo("A 区 3 号架");
        var preserved=tasks.update(task.id(),request);
        assertThat(preserved.targets()).extracting(ProductionTaskService.TargetResponse::found).containsExactly(true,true,false);
        assertThatThrownBy(()->tasks.saveFindings(task.id(),List.of(new ProductionTaskService.FindingRequest(raw,true,null)))).hasMessageContaining("任务物料已变更");
        var confirmed=tasks.saveFindings(task.id(),List.of(
                new ProductionTaskService.FindingRequest(raw,true,"A 区 3 号架"),
                new ProductionTaskService.FindingRequest(inner,true,null),
                new ProductionTaskService.FindingRequest(third,true,"   ")));
        assertThat(confirmed.targets()).allMatch(ProductionTaskService.TargetResponse::found);
        assertThat(confirmed.targets().get(2).foundLocation()).isNull();
        // Unchecking must block starting again, even after all materials were confirmed.
        tasks.saveFindings(task.id(),List.of(
                new ProductionTaskService.FindingRequest(raw,false,null),
                new ProductionTaskService.FindingRequest(inner,true,null),
                new ProductionTaskService.FindingRequest(third,true,null)));
        assertThatThrownBy(()->tasks.startProduction(task.id())).hasMessageContaining("全部物料");
        tasks.saveFindings(task.id(),confirmed.targets().stream().map(target->new ProductionTaskService.FindingRequest(target.productId(),true,target.foundLocation())).toList());
        assertThat(tasks.startProduction(task.id()).status()).isEqualTo(ProductionTask.Status.IN_PROGRESS);
        assertThatThrownBy(()->tasks.saveFindings(task.id(),List.of())).hasMessageContaining("任务预告");
    }
    @Test void taskHistoryKeepsEachDeliveryPackagingAndDirection(){
        var task=tasks.create(plan(20000,30,ProductionTask.OutputQuantityBasis.BOX));
        var issued=movement(task.id(),raw,"22677",2,1,20L,5,100,false);
        move(task.id(),raw,"22678",300,false);
        move(task.id(),raw,"22677",10,true);
        movement(task.id(),output,"22678",3,1,4L,0,28,false);
        var rows=tasks.detail(task.id()).movements();
        assertThat(rows).hasSize(4);
        var delivery=rows.stream().filter(m->m.id().equals(issued.id())).findFirst().orElseThrow();
        assertThat(delivery.direction()).isEqualTo(MovementEnums.Direction.WAREHOUSE_TO_PRODUCTION);
        var item=delivery.items().getFirst();
        assertThat(item.productId()).isEqualTo(raw);
        assertThat(item.materialBatch()).isEqualTo("22677");
        assertThat(item.totalCartons()).isEqualTo(3);
        assertThat(item.totalQuantity()).isEqualTo(225);
        assertThat(item.looseUnits()).isEqualTo(5);
        assertThat(item.packaging()).containsExactly(new MaterialQuantity.Packaging("FULL",100L,2),new MaterialQuantity.Packaging("TAIL",20L,1));
        assertThat(rows.stream().filter(ProductionTaskService.MovementResponse::returnMovement)).hasSize(1);
        assertThat(rows.stream().filter(m->m.direction()==MovementEnums.Direction.PRODUCTION_TO_WAREHOUSE&&!m.returnMovement()).findFirst().orElseThrow().items().getFirst().productId()).isEqualTo(output);
    }
    @Test void deletingTaskPreservesActiveAndVoidedMovements(){
        var task=tasks.create(plan(20000,30,ProductionTask.OutputQuantityBasis.BOX));
        var issue=move(task.id(),raw,"22677",1000,false);
        var receipt=move(task.id(),output,"22678",10,false);
        historicalVoid(receipt.id(),"correction");
        tasks.delete(task.id());
        assertThatThrownBy(()->tasks.detail(task.id())).hasMessageContaining("找不到");
        assertThat(tasks.list(null)).extracting(ProductionTaskService.Response::id).doesNotContain(task.id());
        assertThat(movements.detail(issue.id()).productionTaskId()).isNull();
        assertThat(movements.detail(issue.id()).items().getFirst().totalUnits()).isEqualTo(1000);
        assertThat(movements.detail(receipt.id()).productionTaskId()).isNull();
        assertThat(movements.detail(receipt.id()).status()).isEqualTo(MovementEnums.Status.VOID);
    }
    @Test void taskDeleteEndpointRequiresLoginAndReturnsNoContent() throws Exception {
        var task=tasks.create(plan(20000,30,ProductionTask.OutputQuantityBasis.BOX));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/production-tasks/"+task.id()))
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isUnauthorized());
        assertThat(tasks.detail(task.id()).id()).isEqualTo(task.id());
        var session=new org.springframework.mock.web.MockHttpSession();
        session.setAttribute(nz.co.warehouse.auth.AuthController.AUTH_SESSION_KEY,true);
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/production-tasks/"+task.id()).session(session))
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isNoContent());
        assertThatThrownBy(()->tasks.detail(task.id())).hasMessageContaining("找不到");
    }
    @Test void productionAndLossUseActualNetIssuesRatherThanPlannedDemand(){
        var task=tasks.create(plan(20000,1,ProductionTask.OutputQuantityBasis.UNIT));
        move(task.id(),raw,"22677",10000,false);move(task.id(),output,"22678",9000,false);
        var result=tasks.detail(task.id());
        assertThat(result.targets().getFirst().progressPercent()).isEqualTo(50);
        assertThat(result.output().productionPercent()).isEqualByComparingTo("90");
        assertThat(result.output().lossPercent()).isEqualByComparingTo("10");
        move(task.id(),output,"22677",1000,false);
        result=tasks.detail(task.id());
        assertThat(result.targets().getFirst().progressPercent()).isEqualTo(50);
        assertThat(result.output().productionPercent()).isEqualByComparingTo("100");
        assertThat(result.output().lossPercent()).isEqualByComparingTo("0");
        assertThat(result.status()).isEqualTo(ProductionTask.Status.IN_PROGRESS);
        assertThat(tasks.status(task.id(),ProductionTask.Status.COMPLETED).output().provisional()).isFalse();
        assertThatThrownBy(()->move(task.id(),raw,"22677",1,false)).hasMessageContaining("已完成");
        tasks.status(task.id(),ProductionTask.Status.IN_PROGRESS);
        assertThatCode(()->move(task.id(),raw,"22677",1,false)).doesNotThrowAnyException();
    }
    @Test void theoreticalReturnIsRoundedToWholeInventoryUnits(){
        var task=tasks.create(plan(7,1,ProductionTask.OutputQuantityBasis.UNIT));
        move(task.id(),raw,"22677",3,false);
        move(task.id(),inner,"22677",2144,false);

        var packagingTarget=tasks.detail(task.id()).targets().stream()
                .filter(target->target.productId().equals(inner)).findFirst().orElseThrow();
        assertThat(packagingTarget.theoreticalReturnQuantity()).isEqualByComparingTo("1");
        assertThat(packagingTarget.theoreticalReturnQuantity().scale()).isZero();
    }
    @Test void twentyEightBoxesWithThirtyUnitsIncludesThreeBoxTail(){
        var task=tasks.create(plan(120000,30,ProductionTask.OutputQuantityBasis.BOX));
        move(task.id(),raw,"22677",120000,false);
        var receipt=movement(task.id(),output,"22678",142,1,3L,0,28,false);
        assertThat(receipt.totalCartons()).isEqualTo(143);
        assertThat(receipt.items().getFirst().totalUnits()).isEqualTo(3979);
        var result=tasks.detail(task.id()).output();
        assertThat(result.receivedBoxes()).isEqualByComparingTo("3979");
        assertThat(result.producedQuantity()).isEqualByComparingTo("119370");
        assertThat(result.productionPercent()).isEqualByComparingTo("99.48");
        assertThat(result.lossPercent()).isEqualByComparingTo("0.52");
        assertThatThrownBy(()->tasks.update(task.id(),plan(120000,20,ProductionTask.OutputQuantityBasis.BOX))).hasMessageContaining("包装换算");
    }
    @Test void unitBasedReceiptsAndReturnsUseCorrectDirectionsAndVoidsAreExcluded(){
        var task=tasks.create(plan(20000,30,ProductionTask.OutputQuantityBasis.UNIT));
        move(task.id(),raw,"22677",10000,false);
        var returned=move(task.id(),raw,"22678",1000,true);
        var receipt=movement(task.id(),output,"22677",10,1,90L,510,840,false);
        assertThat(receipt.items().getFirst().totalUnits()).isEqualTo(9000);
        assertThat(tasks.detail(task.id()).output().productionPercent()).isEqualByComparingTo("100");
        assertThat(tasks.detail(task.id()).output().netIssuedQuantity()).isEqualTo(9000);
        historicalVoid(returned.id(),"correction");
        assertThat(tasks.detail(task.id()).output().productionPercent()).isEqualByComparingTo("90");
        historicalVoid(receipt.id(),"correction");
        assertThat(tasks.detail(task.id()).output().receivedQuantity()).isZero();
        assertThat(tasks.linkableBatches(new ProductionTaskService.LinkRequest(List.of(new ProductionTaskService.BatchSelection(raw,"22677")),MovementEnums.Direction.PRODUCTION_TO_WAREHOUSE,true))).extracting(ProductionTaskService.LinkOption::id).contains(task.id());
        assertThat(tasks.linkableBatches(new ProductionTaskService.LinkRequest(List.of(new ProductionTaskService.BatchSelection(inner,"22677")),MovementEnums.Direction.PRODUCTION_TO_WAREHOUSE,false))).extracting(ProductionTaskService.LinkOption::id).doesNotContain(task.id());
        assertThatThrownBy(()->move(task.id(),output,"22677",3,true)).hasMessageContaining("不适用于");
    }
    @Test void noIssuesDoesNotReportFalseProductionOrLossRates(){
        var task=tasks.create(plan(20000,30,ProductionTask.OutputQuantityBasis.BOX));
        assertThat(task.output().productionPercent()).isNull();
        assertThat(task.output().lossPercent()).isNull();
        move(task.id(),output,"22677",3,false);
        assertThat(tasks.detail(task.id()).output().productionPercent()).isNull();
    }
    @Test void legacyBatchTargetsAggregateOnceAndCanBeEditedWithoutLosingMovements(){
        var task=tasks.create(new ProductionTaskService.SaveRequest(raw,2000,LocalDate.now(),"OLD",null));
        jdbc.update("update production_task_target set material_batch='22677' where production_task_id=?",task.id());
        jdbc.update("insert into production_task_target(production_task_id,product_id,material_batch,target_quantity,sort_order) values(?,?,'22678',3000,1)",task.id(),raw);
        move(task.id(),raw,"22677",2000,false);move(task.id(),raw,"22678",3100,false);
        var target=tasks.detail(task.id()).targets().getFirst();
        assertThat(target.targetQuantity()).isEqualTo(5000);
        assertThat(target.completedQuantity()).isEqualTo(5100);
        tasks.update(task.id(),new ProductionTaskService.SaveRequest(raw,5000,LocalDate.now(),"OLD",null));
        assertThat(tasks.detail(task.id()).targets()).singleElement().satisfies(t->assertThat(t.completedQuantity()).isEqualTo(5100));
        assertThat(tasks.detail(task.id()).movements()).hasSize(2);
    }
    @Test void outputCanBeAddedLaterAndRequiresAValidPrimaryMaterial(){
        var task=tasks.create(new ProductionTaskService.SaveRequest(raw,20000,LocalDate.now(),"LATER",null));
        assertThat(tasks.linkableBatches(new ProductionTaskService.LinkRequest(List.of(new ProductionTaskService.BatchSelection(output,"22677")),MovementEnums.Direction.PRODUCTION_TO_WAREHOUSE,false))).extracting(ProductionTaskService.LinkOption::id).doesNotContain(task.id());
        assertThat(tasks.update(task.id(),plan(20000,30,ProductionTask.OutputQuantityBasis.BOX)).output()).isNotNull();
        assertThat(tasks.linkableBatches(new ProductionTaskService.LinkRequest(List.of(new ProductionTaskService.BatchSelection(output,"22678")),MovementEnums.Direction.PRODUCTION_TO_WAREHOUSE,false))).extracting(ProductionTaskService.LinkOption::id).contains(task.id());
    }
    @Test void unknownPrimaryQuantitySuppressesPercentagesInsteadOfShowingFalseLoss(){
        var task=tasks.create(plan(20000,30,ProductionTask.OutputQuantityBasis.BOX));
        move(task.id(),raw,"22677",10000,false);move(task.id(),output,"22677",300,false);
        movements.create(new MovementDtos.SaveRequest(UUID.randomUUID().toString(),MovementEnums.Direction.WAREHOUSE_TO_PRODUCTION,Instant.now(),person,person,null,false,task.id(),null,
            List.of(new MovementDtos.ItemRequest(raw,"CODE",0,0,null,true,null,List.of(),null,0,null,null,null,"22678"))));
        assertThat(tasks.detail(task.id()).output().productionPercent()).isNull();
        assertThat(tasks.detail(task.id()).output().lossPercent()).isNull();
        assertThat(tasks.detail(task.id()).targets().getFirst().unknownQuantityCount()).isEqualTo(1);
    }
    @Test void invalidOrIncompletePackingCannotBeSaved(){
        var targets=List.of(new ProductionTaskService.TargetRequest(raw,20000));
        assertThatThrownBy(()->tasks.create(new ProductionTaskService.SaveRequest(null,null,LocalDate.now(),"INVALID",null,targets,output,null,"Invalid",null,28,null,ProductionTask.OutputQuantityBasis.UNIT,raw))).hasMessageContaining("每盒数量");
        assertThatThrownBy(()->tasks.create(new ProductionTaskService.SaveRequest(null,null,LocalDate.now(),"INVALID",null,targets,output,null,"Invalid",null,28,30,ProductionTask.OutputQuantityBasis.UNIT,inner))).hasMessageContaining("主料");
        assertThatThrownBy(()->tasks.create(new ProductionTaskService.SaveRequest(null,null,LocalDate.now(),"INVALID",null,targets,output,null,"Invalid",null,Integer.MAX_VALUE,30,ProductionTask.OutputQuantityBasis.UNIT,raw))).hasMessageContaining("超出");
    }
}
