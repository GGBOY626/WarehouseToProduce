package nz.co.warehouse.inventory;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity @Table(name="warehouse_pallet_photo",uniqueConstraints=@UniqueConstraint(columnNames={"pallet_id","photo_id"}))
@Getter @Setter @NoArgsConstructor
public class WarehousePalletPhoto {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="pallet_id",nullable=false) private WarehousePallet pallet;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="photo_id",nullable=false) private WarehousePhoto photo;
}
