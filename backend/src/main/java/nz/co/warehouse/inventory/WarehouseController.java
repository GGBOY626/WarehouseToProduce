package nz.co.warehouse.inventory;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;

@RestController @RequestMapping("/api/warehouse") @RequiredArgsConstructor
public class WarehouseController {
    private final WarehouseService service;
    private final WarehousePhotoService photos;
    @PostMapping("/photos") public WarehousePhotoService.Response upload(@RequestParam("file") org.springframework.web.multipart.MultipartFile file){return photos.upload(file);}
    @GetMapping("/photos/{id}/content") public org.springframework.http.ResponseEntity<byte[]> photo(@PathVariable long id){return org.springframework.http.ResponseEntity.ok().contentType(org.springframework.http.MediaType.IMAGE_JPEG).header("X-Content-Type-Options","nosniff").cacheControl(org.springframework.http.CacheControl.maxAge(java.time.Duration.ofDays(30)).cachePublic()).body(photos.content(id));}
    @DeleteMapping("/photos/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void discardPhoto(@PathVariable long id){photos.discard(id);}
    @GetMapping public WarehouseService.Overview overview(){return service.overview();}
    @GetMapping("/history") public WarehouseService.History history(@RequestParam(required=false) Long palletId,@RequestParam(defaultValue="0") int page){return service.history(palletId,page);}
    @PostMapping("/aisles") public WarehouseService.AreaResponse createAisle(@Valid @RequestBody WarehouseService.AreaRequest r){return service.createAisle(r);}
    @PutMapping("/aisles/{id}") public WarehouseService.AreaResponse updateAisle(@PathVariable long id,@Valid @RequestBody WarehouseService.AreaRequest r){return service.updateAisle(id,r);}
    @DeleteMapping("/aisles/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void deleteAisle(@PathVariable long id,@RequestParam long version){service.deleteAisle(id,version);}
    @PostMapping("/pallets") public WarehouseService.PalletResponse create(@Valid @RequestBody WarehouseService.SaveRequest r){return service.create(r);}
    @PutMapping("/pallets/{id}") public WarehouseService.PalletResponse update(@PathVariable long id,@Valid @RequestBody WarehouseService.SaveRequest r){return service.update(id,r);}
    @PostMapping("/pallets/{id}/photos") public WarehouseService.PalletResponse addPhoto(@PathVariable long id,@RequestParam("file") org.springframework.web.multipart.MultipartFile file){return service.addPhoto(id,file);}
    @DeleteMapping("/pallets/{id}/photos/{photoId}") public WarehouseService.PalletResponse removePhoto(@PathVariable long id,@PathVariable long photoId){return service.removePhoto(id,photoId);}
    @DeleteMapping("/pallets/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void delete(@PathVariable long id,@RequestParam long version){service.delete(id,version);}
}
