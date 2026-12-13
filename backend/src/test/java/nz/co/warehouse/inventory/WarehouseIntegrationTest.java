package nz.co.warehouse.inventory;

import com.fasterxml.jackson.databind.ObjectMapper;
import nz.co.warehouse.auth.AuthController;
import nz.co.warehouse.product.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:warehouse_inventory;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver","spring.jpa.hibernate.ddl-auto=create-drop","spring.flyway.enabled=false"})
@AutoConfigureMockMvc
class WarehouseIntegrationTest {
    @Autowired WarehouseService service;
    @Autowired WarehouseAreaRepository areas;
    @Autowired ProductService products;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired WarehousePhotoService photos;
    Long productId,secondProductId;
    WarehouseArea rack;
    @BeforeEach void setup(){
        productId=product("个");secondProductId=product("条");
        rack=new WarehouseArea();rack.setName("Rack-"+UUID.randomUUID());rack.setKind(WarehouseArea.Kind.RACK);rack.setLanes(3);rack=areas.saveAndFlush(rack);
    }
    Long product(String unit){String name="stock-"+UUID.randomUUID();return products.create(new ProductDtos.Request(name,name,null,ProductUsage.WAREHOUSE_TO_PRODUCTION,null,unit,false,List.of(),List.of())).id();}
    WarehouseService.SaveRequest request(Long area,String lane,int position,Long version){return new WarehouseService.SaveRequest("TP-"+UUID.randomUUID(),area,lane,position,"现场记录",List.of(new WarehouseService.ItemRequest(productId,"22334",2000L,2),new WarehouseService.ItemRequest(secondProductId,"22335",null,3)),version);}
    MockHttpSession session(){var s=new MockHttpSession();s.setAttribute(AuthController.AUTH_SESSION_KEY,true);return s;}

    WarehouseService.SaveRequest manual(String name,String rawBatch,Long photoId,Long version,int position){
        return new WarehouseService.SaveRequest("Manual-"+UUID.randomUUID(),rack.getId(),"LOWER",position,null,
            List.of(new WarehouseService.ItemRequest(null,null,null,null,name,null,null,rawBatch,photoId)),version);
    }
    byte[] image() throws Exception {
        var out=new java.io.ByteArrayOutputStream();javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(32,24,java.awt.image.BufferedImage.TYPE_INT_RGB),"png",out);return out.toByteArray();
    }
    @Test void nameOnlyEntryCanBeCreatedEditedAndReadWithoutCreatingCatalogProduct() throws Exception {
        String name="future-use-"+UUID.randomUUID();
        var input=manual(name,null,null,null,5);
        var result=mvc.perform(post("/api/warehouse/pallets").session(session()).contentType("application/json").content(json.writeValueAsString(input)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].productName").value(name)).andExpect(jsonPath("$.items[0].productId").isEmpty())
            .andExpect(jsonPath("$.items[0].batch").isEmpty()).andExpect(jsonPath("$.items[0].quantity").isEmpty()).andReturn();
        var p=json.readValue(result.getResponse().getContentAsString(),WarehouseService.PalletResponse.class);
        var edited=service.update(p.id(),manual(name,"RAW-2266",null,p.version(),6));
        assertThat(edited.items().getFirst().rawMaterialBatch()).isEqualTo("RAW-2266");
        assertThat(edited.items().getFirst().productId()).isNull();
        assertThat(products.search(name,true,null)).isEmpty();
        mvc.perform(get("/api/warehouse")).andExpect(status().isOk());
        mvc.perform(post("/api/warehouse/pallets").session(session()).contentType("application/json").content(json.writeValueAsString(manual("  ",null,null,null,3))))
            .andExpect(status().isBadRequest());
    }
    @Test void selectedCatalogProductKeepsWarehouseSpecificManualCodeOverride(){
        String name="catalog-override-"+UUID.randomUUID();
        var product=products.create(new ProductDtos.Request(name,"CATALOG-CODE",null,null,ProductUsage.WAREHOUSE_TO_PRODUCTION,null,"个",false,List.of(),List.of(),null,List.of(),List.of("CATALOG-CODE")));
        var item=new WarehouseService.ItemRequest(product.id(),"BATCH-OVERRIDE",5L,null,null,"PALLET-SKU",null,null,null,null,null,null,null,true);
        var saved=service.create(new WarehouseService.SaveRequest("TP-"+UUID.randomUUID(),rack.getId(),"LOWER",5,null,List.of(item),null));
        assertThat(saved.items().getFirst().materialCode()).isEqualTo("PALLET-SKU");
        assertThat(saved.items().getFirst().batch()).isEqualTo("BATCH-OVERRIDE");
    }
    @Test void selectedProductsCanUseOptionalWarehouseSpecificUnitsForFinishedAndRawItems(){
        var items=List.of(
            new WarehouseService.ItemRequest(productId,null,40L,null,null,null,null,"个",null,null,null,null,null,false),
            new WarehouseService.ItemRequest(secondProductId,null,20L,null,null,null,null,"盒",null,null,null,null,null,true),
            new WarehouseService.ItemRequest(productId,null,10L,null,null,null,null,"箱",null,null,null,null,null,true),
            new WarehouseService.ItemRequest(secondProductId,null,5L,null,null,null,null,"",null,null,null,null,null,false));
        var saved=service.create(new WarehouseService.SaveRequest("TP-"+UUID.randomUUID(),rack.getId(),"LOWER",5,null,items,null));
        assertThat(saved.items()).extracting(WarehouseService.ItemResponse::unit).containsExactly("个","盒","箱",null);
    }
    @Test void rawBatchAndPhotoSurviveEditsAndRemovalHistory() throws Exception {
        var file=new org.springframework.mock.web.MockMultipartFile("file","sample.png","image/png",image());
        var photo=photos.upload(file);
        var p=service.create(manual("未建档原料","RAW-77",photo.id(),null,5));
        assertThat(p.items().getFirst().photoUrl()).isEqualTo(photo.url());
        photos.discard(photo.id()); // Saved photos are retained, including history references.
        mvc.perform(get(photo.url())).andExpect(status().isOk()).andExpect(content().contentType("image/jpeg"));
        var edited=service.update(p.id(),manual("未建档原料","RAW-78",photo.id(),p.version(),6));
        assertThat(edited.items().getFirst().photoId()).isEqualTo(photo.id());
        var without=service.update(p.id(),manual("未建档原料",null,null,edited.version(),6));
        assertThat(without.items().getFirst().photoUrl()).isNull();
        service.delete(p.id(),without.version());
        assertThat(service.history(p.id(),0).content()).anySatisfy(e->assertThat(e.getBeforeState()).contains("RAW-77",photo.url()));
        mvc.perform(get(photo.url())).andExpect(status().isOk());
    }
    @Test void palletSupportsOptionalGalleryPhotosAcrossCreateEditAndHistory() throws Exception {
        var first=photos.upload(new org.springframework.mock.web.MockMultipartFile("file","one.png","image/png",image()));
        var second=photos.upload(new org.springframework.mock.web.MockMultipartFile("file","two.png","image/png",image()));
        var item=manual("photo-pallet",null,null,null,5).items();
        var created=service.create(new WarehouseService.SaveRequest("Pallet-photo-1",rack.getId(),"LOWER",5,"",item,List.of(first.id()),null));
        assertThat(created.photos()).extracting(WarehouseService.PalletPhotoResponse::id).containsExactly(first.id());
        var edited=service.update(created.id(),new WarehouseService.SaveRequest(created.code(),rack.getId(),"LOWER",5,"",item,List.of(first.id(),second.id()),created.version()));
        assertThat(edited.photos()).extracting(WarehouseService.PalletPhotoResponse::id).containsExactly(first.id(),second.id());
        var removed=service.update(created.id(),new WarehouseService.SaveRequest(created.code(),rack.getId(),"LOWER",5,"",item,List.of(),edited.version()));
        assertThat(removed.photos()).isEmpty();
        assertThat(service.history(created.id(),0).content()).anySatisfy(event->assertThat(event.getBeforeState()).contains(second.url()));
        mvc.perform(get(first.url())).andExpect(status().isOk());
        mvc.perform(get(second.url())).andExpect(status().isOk());
    }
    @Test void photoCanBeUploadedAndAttachedDirectlyToAnExistingPallet() throws Exception {
        var created=service.create(manual("direct-photo-pallet",null,null,null,5));
        var result=mvc.perform(multipart("/api/warehouse/pallets/"+created.id()+"/photos")
                .file(new org.springframework.mock.web.MockMultipartFile("file","direct.png","image/png",image())))
            .andExpect(status().isOk()).andExpect(jsonPath("$.photos").isArray()).andExpect(jsonPath("$.photos.length()").value(1)).andReturn();
        var updated=json.readValue(result.getResponse().getContentAsString(),WarehouseService.PalletResponse.class);
        assertThat(updated.photos()).hasSize(1);
        assertThat(updated.version()).isGreaterThan(created.version());
        mvc.perform(get(updated.photos().getFirst().url())).andExpect(status().isOk());
        String photoUrl=updated.photos().getFirst().url();
        var removedResult=mvc.perform(delete("/api/warehouse/pallets/"+created.id()+"/photos/"+updated.photos().getFirst().id()))
            .andExpect(status().isOk()).andExpect(jsonPath("$.photos").isEmpty()).andReturn();
        var removed=json.readValue(removedResult.getResponse().getContentAsString(),WarehouseService.PalletResponse.class);
        assertThat(removed.photos()).isEmpty();
        assertThat(service.history(created.id(),0).content()).anySatisfy(event->assertThat(event.getBeforeState()).contains(photoUrl));
        mvc.perform(get(photoUrl)).andExpect(status().isOk());
    }
    @Test void photoUploadIsPublicRejectsNonImagesAndCleansUnsavedUploads() throws Exception {
        var file=new org.springframework.mock.web.MockMultipartFile("file","sample.png","image/png",image());
        mvc.perform(multipart("/api/warehouse/photos").file(new org.springframework.mock.web.MockMultipartFile("file","fake.jpg","image/jpeg","not an image".getBytes()))).andExpect(status().isBadRequest());
        var result=mvc.perform(multipart("/api/warehouse/photos").file(file)).andExpect(status().isOk()).andReturn();
        var photo=json.readValue(result.getResponse().getContentAsString(),WarehousePhotoService.Response.class);
        mvc.perform(get(photo.url())).andExpect(status().isOk());
        mvc.perform(delete("/api/warehouse/photos/"+photo.id())).andExpect(status().isNoContent());
        mvc.perform(get(photo.url())).andExpect(status().isNotFound());
        assertThatThrownBy(()->service.create(manual("Missing photo",null,photo.id(),null,5))).hasMessageContaining("照片不存在");
    }
    @Test void rowAAisleOffersAllFourLanesAndRetainsShelfLevels(){
        var aisle=service.createAisle(new WarehouseService.AreaRequest("A-aisle-"+UUID.randomUUID(),4,null,"AA"));
        for(String lane:List.of("LEFT_1","LEFT_2","RIGHT_1","RIGHT_2")){
            var p=service.create(request(aisle.id(),lane,1,null));assertThat(p.location()).contains("AA 排旁");
        }
        service.create(request(rack.getId(),"UPPER",5,null));
        assertThatThrownBy(()->service.updateAisle(aisle.id(),new WarehouseService.AreaRequest(aisle.name(),2,aisle.version(),"AA"))).hasMessageContaining("四排");
    }

    @Test void mixedPalletMoveAndRemovalRetainHistory(){
        var p=service.create(request(rack.getId(),"UPPER",5,null));
        assertThat(p.items()).hasSize(2);assertThat(p.items().get(1).quantity()).isNull();
        var aisle=service.createAisle(new WarehouseService.AreaRequest("Aisle-"+UUID.randomUUID(),4,null));
        var updated=service.update(p.id(),request(aisle.id(),"RIGHT_2",3,p.version()));
        assertThat(updated.location()).contains("右二","03");assertThat(updated.version()).isGreaterThan(p.version());
        assertThat(service.history(p.id(),0).content()).hasSize(2);
        assertThatThrownBy(()->service.update(p.id(),request(rack.getId(),"LOWER",6,p.version()))).hasMessageContaining("已被更新");
        assertThatThrownBy(()->service.delete(p.id(),p.version())).hasMessageContaining("已被更新");
        service.delete(p.id(),updated.version());
        assertThat(service.overview().pallets()).noneMatch(row->row.id().equals(p.id()));
        var history=service.history(p.id(),0).content();assertThat(history).hasSize(3);
        assertThat(history.getFirst().getAction()).isEqualTo("DELETE");assertThat(history.getFirst().getBeforeState()).contains("22334","22335");
        // The vacated physical position can be used again.
        service.create(request(aisle.id(),"RIGHT_2",3,null));
    }
    @Test void occupiedLocationAndIllegalLanesAreRejected(){
        service.create(request(rack.getId(),"LOWER",5,null));
        service.create(request(rack.getId(),"LOWER",16,null));
        assertThatThrownBy(()->service.create(request(rack.getId(),"LOWER",17,null))).hasMessageContaining("货架位置");
        assertThatThrownBy(()->service.create(request(rack.getId(),"LOWER",5,null))).hasMessageContaining("已有托盘");
        assertThatThrownBy(()->service.create(request(rack.getId(),"LEFT_1",5,null))).hasMessageContaining("货架位置");
        var aisle=service.createAisle(new WarehouseService.AreaRequest("Aisle-"+UUID.randomUUID(),2,null));
        assertThatThrownBy(()->service.create(request(aisle.id(),"LEFT_2",1,null))).hasMessageContaining("无效");
        assertThatThrownBy(()->service.createAisle(new WarehouseService.AreaRequest("Bad",3,null))).hasMessageContaining("两排或四排");
    }
    @Test void aisleCannotShrinkOrDisappearWhileOccupied(){
        var a=service.createAisle(new WarehouseService.AreaRequest("Aisle-"+UUID.randomUUID(),4,null));
        var p=service.create(request(a.id(),"LEFT_2",1,null));
        assertThatThrownBy(()->service.updateAisle(a.id(),new WarehouseService.AreaRequest(a.name(),2,a.version()))).hasMessageContaining("先移走");
        assertThatThrownBy(()->service.deleteAisle(a.id(),a.version())).hasMessageContaining("先移走");
        service.delete(p.id(),p.version());
        var narrowed=service.updateAisle(a.id(),new WarehouseService.AreaRequest(a.name(),2,a.version()));
        service.deleteAisle(a.id(),narrowed.version());
        assertThatThrownBy(()->service.deleteAisle(rack.getId(),rack.getVersion())).hasMessageContaining("固定库区");
    }
    @Test void inventoryReferencesProtectProductsAndItemOnlyEditAdvancesVersion(){
        var p=service.create(request(rack.getId(),"MIDDLE",6,null));
        assertThatThrownBy(()->products.delete(productId)).hasMessageContaining("在库托盘");
        var edited=service.update(p.id(),new WarehouseService.SaveRequest(p.code(),p.areaId(),p.lane(),p.position(),p.notes(),List.of(new WarehouseService.ItemRequest(productId,"22334",1000L,1)),p.version()));
        assertThat(edited.version()).isGreaterThan(p.version());assertThat(edited.items().getFirst().quantity()).isEqualTo(1000);
        assertThat(service.history(p.id(),0).content().getFirst().getBeforeState()).contains("2000");
    }
    @Test void warehouseWriteRoutesArePublic() throws Exception {
        var p=service.create(request(rack.getId(),"LOWER",5,null));
        mvc.perform(get("/api/warehouse")).andExpect(status().isOk()).andExpect(jsonPath("$.areas").isArray());
        mvc.perform(get("/api/warehouse/history")).andExpect(status().isOk());
        String body=json.writeValueAsString(request(rack.getId(),"LOWER",6,p.version()));
        var created=mvc.perform(post("/api/warehouse/pallets").contentType("application/json").content(body)).andExpect(status().isOk()).andExpect(jsonPath("$.position").value(6)).andReturn();
        var saved=json.readValue(created.getResponse().getContentAsString(),WarehouseService.PalletResponse.class);
        var edit=json.writeValueAsString(request(rack.getId(),"LOWER",7,saved.version()));
        var updated=mvc.perform(put("/api/warehouse/pallets/"+saved.id()).contentType("application/json").content(edit)).andExpect(status().isOk()).andReturn();
        var edited=json.readValue(updated.getResponse().getContentAsString(),WarehouseService.PalletResponse.class);
        mvc.perform(delete("/api/warehouse/pallets/"+edited.id()).param("version",Long.toString(edited.version()))).andExpect(status().isNoContent());
        var aisleCreated=mvc.perform(post("/api/warehouse/aisles").contentType("application/json").content(json.writeValueAsString(new WarehouseService.AreaRequest("Public aisle",2,null))))
            .andExpect(status().isOk()).andReturn();
        var aisle=json.readValue(aisleCreated.getResponse().getContentAsString(),WarehouseService.AreaResponse.class);
        var aisleUpdated=mvc.perform(put("/api/warehouse/aisles/"+aisle.id()).contentType("application/json").content(json.writeValueAsString(new WarehouseService.AreaRequest("Updated public aisle",2,aisle.version()))))
            .andExpect(status().isOk()).andReturn();
        var updatedAisle=json.readValue(aisleUpdated.getResponse().getContentAsString(),WarehouseService.AreaResponse.class);
        mvc.perform(delete("/api/warehouse/aisles/"+updatedAisle.id()).param("version",Long.toString(updatedAisle.version()))).andExpect(status().isNoContent());
    }
    @Test void invalidPositionQuantityAndEmptyPalletReturnBadRequest() throws Exception {
        var body=json.valueToTree(request(rack.getId(),"LOWER",1,null));
        ((com.fasterxml.jackson.databind.node.ObjectNode)body).put("position",0);
        mvc.perform(post("/api/warehouse/pallets").session(session()).contentType("application/json").content(body.toString())).andExpect(status().isBadRequest());
        ((com.fasterxml.jackson.databind.node.ObjectNode)body).put("position",1);
        ((com.fasterxml.jackson.databind.node.ObjectNode)body.get("items").get(0)).put("quantity",-1);
        mvc.perform(post("/api/warehouse/pallets").session(session()).contentType("application/json").content(body.toString())).andExpect(status().isBadRequest());
        ((com.fasterxml.jackson.databind.node.ObjectNode)body).putArray("items");
        mvc.perform(post("/api/warehouse/pallets").session(session()).contentType("application/json").content(body.toString())).andExpect(status().isBadRequest());
    }
}
