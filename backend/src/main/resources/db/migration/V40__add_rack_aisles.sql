INSERT INTO warehouse_area (kind,name,lanes,rack_row,created_at,updated_at)
SELECT 'AISLE','AA 排过道',4,'AA',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM warehouse_area WHERE kind='AISLE' AND rack_row='AA');

INSERT INTO warehouse_area (kind,name,lanes,rack_row,created_at,updated_at)
SELECT 'AISLE','BB 排过道',2,'BB',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM warehouse_area WHERE kind='AISLE' AND rack_row='BB');

INSERT INTO warehouse_area (kind,name,lanes,rack_row,created_at,updated_at)
SELECT 'AISLE','CC 排过道',2,'CC',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM warehouse_area WHERE kind='AISLE' AND rack_row='CC');

INSERT INTO warehouse_area (kind,name,lanes,rack_row,created_at,updated_at)
SELECT 'AISLE','EE 排过道',2,'EE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM warehouse_area WHERE kind='AISLE' AND rack_row='EE');

INSERT INTO warehouse_area (kind,name,lanes,rack_row,created_at,updated_at)
SELECT 'AISLE','FF 排过道',2,'FF',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM warehouse_area WHERE kind='AISLE' AND rack_row='FF');

INSERT INTO warehouse_area (kind,name,lanes,rack_row,created_at,updated_at)
SELECT 'AISLE','HH 排过道',2,'HH',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM warehouse_area WHERE kind='AISLE' AND rack_row='HH');

INSERT INTO warehouse_area (kind,name,lanes,rack_row,created_at,updated_at)
SELECT 'AISLE','KK 排过道',2,'KK',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM warehouse_area WHERE kind='AISLE' AND rack_row='KK');

INSERT INTO warehouse_area (kind,name,lanes,rack_row,created_at,updated_at)
SELECT 'AISLE','LL 排过道',2,'LL',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM warehouse_area WHERE kind='AISLE' AND rack_row='LL');

INSERT INTO warehouse_area (kind,name,lanes,rack_row,created_at,updated_at)
SELECT 'AISLE','RR 排过道',2,'RR',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM warehouse_area WHERE kind='AISLE' AND rack_row='RR');

INSERT INTO warehouse_area (kind,name,lanes,rack_row,created_at,updated_at)
SELECT 'AISLE','SS 排过道',2,'SS',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM warehouse_area WHERE kind='AISLE' AND rack_row='SS');
