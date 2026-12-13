package nz.co.warehouse.inventory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import jakarta.persistence.LockModeType;
import java.util.*;
public interface WarehousePalletRepository extends JpaRepository<WarehousePallet,Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select p from WarehousePallet p where p.id=:id")
    Optional<WarehousePallet> lockById(long id);
    List<WarehousePallet> findAllByOrderByUpdatedAtDescIdDesc();
    boolean existsByAreaId(Long areaId);
    boolean existsByAreaIdAndLaneIn(Long areaId,List<String> lanes);
    boolean existsByAreaIdAndLaneAndPositionAndIdNot(Long areaId,String lane,int position,Long id);
}
