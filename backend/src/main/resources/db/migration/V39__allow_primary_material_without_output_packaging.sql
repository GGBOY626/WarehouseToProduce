ALTER TABLE production_task
    DROP CHECK chk_task_output_packaging;

ALTER TABLE production_task
    ADD CONSTRAINT chk_task_output_packaging CHECK (
        (output_boxes_per_carton IS NULL AND output_units_per_box IS NULL AND output_quantity_basis IS NULL)
        OR (output_product_id IS NOT NULL AND output_boxes_per_carton IS NOT NULL AND output_units_per_box IS NOT NULL
            AND output_quantity_basis IS NOT NULL AND output_boxes_per_carton > 0 AND output_units_per_box > 0
            AND output_quantity_basis IN ('BOX','UNIT') AND primary_material_product_id IS NOT NULL)
    );
