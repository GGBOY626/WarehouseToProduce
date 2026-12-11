import test from 'node:test';
import assert from 'node:assert/strict';
import {emptyWarehouseFilters,searchWarehouse,selectWarehouseBoardLocation,changeWarehouseScope,filterWarehousePallets} from '../src/utils/warehouse.ts';

const areas=[{id:1,name:'AA',kind:'RACK'},{id:2,name:'BB',kind:'RACK'},{id:3,name:'BB aisle',kind:'AISLE',rackRow:'BB'}];
const pallets=[{id:1,areaId:1,kind:'RACK',lane:'LOWER',items:[{productName:'First',finished:false}]},{id:2,areaId:2,kind:'RACK',lane:'UPPER',items:[{productName:'Other',finished:true}]},{id:3,areaId:3,kind:'AISLE',lane:'LEFT_1',items:[{productName:'Other',finished:false}]}];
const ids=f=>filterWarehousePallets(pallets,areas,f).map(p=>p.id);

test('typing after board selection searches other racks and aisles',()=>{
  const selected=selectWarehouseBoardLocation(areas[0],'LOWER');
  assert.deepEqual(ids(selected),[1]);
  const search=searchWarehouse(selected,'Other');
  assert.equal(search.areaId,undefined);
  assert.equal(search.lane,'');
  assert.equal(search.row,'');
  assert.deepEqual(ids(search),[2,3]);
});
test('manual row selection removes board position and survives typing',()=>{
  const manual=changeWarehouseScope(selectWarehouseBoardLocation(areas[0],'LOWER'),{row:'BB'});
  const search=searchWarehouse(manual,'Other');
  assert.equal(search.row,'BB');
  assert.deepEqual(ids(search),[2,3]);
});
test('board click clears keyword, manual row and material filters',()=>{
  const previous={...emptyWarehouseFilters(),query:'Other',row:'BB',finished:true,unknownOnly:true};
  const selected=selectWarehouseBoardLocation(areas[0],'LOWER');
  assert.equal(previous.row,'BB');
  assert.deepEqual(selected,{...emptyWarehouseFilters(),areaId:1,lane:'LOWER'});
  assert.deepEqual(ids(selected),[1]);
  assert.deepEqual(ids(selectWarehouseBoardLocation(areas[2])),[3]);
});
