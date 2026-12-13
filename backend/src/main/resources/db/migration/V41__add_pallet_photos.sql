CREATE TABLE warehouse_pallet_photo (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    pallet_id BIGINT UNSIGNED NOT NULL,
    photo_id BIGINT UNSIGNED NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_warehouse_pallet_photo_pair (pallet_id, photo_id),
    KEY idx_warehouse_pallet_photo_photo (photo_id),
    CONSTRAINT fk_warehouse_pallet_photo_pallet FOREIGN KEY (pallet_id) REFERENCES warehouse_pallet (id) ON DELETE CASCADE,
    CONSTRAINT fk_warehouse_pallet_photo_photo FOREIGN KEY (photo_id) REFERENCES warehouse_photo (id)
);
