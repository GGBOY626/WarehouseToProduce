import { test } from 'node:test';
import assert from 'node:assert/strict';
import { taskReceiptCartons } from '../src/utils/taskReceiptCartons.ts';

const output = { productId: 10, receivedQuantity: 8492, quantityBasis: 'UNIT', boxesPerCarton: 28, unitsPerBox: 30 };
const item = (overrides = {}) => ({ productId: 10, totalCartons: 11, looseUnits: 2, packaging: [{ type: 'FULL', cartons: 10, unitsPerCarton: 840 }, { type: 'TAIL', cartons: 1, unitsPerCarton: 90 }], ...overrides });
const receipt = (items, overrides = {}) => ({ status: 'ACTIVE', direction: 'PRODUCTION_TO_WAREHOUSE', returnMovement: false, items, ...overrides });

test('receipts preserve actual carton counts and mark tails separately from unpacked units', () => {
  assert.deepEqual(taskReceiptCartons(output, [receipt([item()])]), { totalCartons: 11, tailCartons: 1, looseUnits: 2 });
});

test('multiple receipts and batches count only the finished product, excluding returns, issues and voids', () => {
  const rows = [
    receipt([item(), item({ totalCartons: 2, looseUnits: 0, packaging: [{ type: 'TAIL', cartons: 2, unitsPerCarton: 60 }] }), item({ productId: 99 })]),
    receipt([item({ totalCartons: 3, looseUnits: 0, packaging: [{ type: 'FULL', cartons: 3, unitsPerCarton: 840 }] })]),
    receipt([item()], { returnMovement: true }),
    receipt([item()], { direction: 'WAREHOUSE_TO_PRODUCTION' }),
    receipt([item()], { status: 'VOIDED' }),
  ];
  assert.deepEqual(taskReceiptCartons(output, rows), { totalCartons: 16, tailCartons: 3, looseUnits: 2 });
});

test('carton counts do not depend on box conversion, overridden totals or unknown quantities', () => {
  assert.deepEqual(taskReceiptCartons({ productId: 10, receivedQuantity: 0 }, [receipt([item({ unknownQuantityCount: 1 })])]), { totalCartons: 11, tailCartons: 1, looseUnits: 2 });
  assert.deepEqual(taskReceiptCartons(output, []), { totalCartons: 0, tailCartons: 0, looseUnits: 0 });
  assert.deepEqual(taskReceiptCartons(output, [receipt([item({ totalCartons: 0, packaging: [] })])]), { totalCartons: 0, tailCartons: 0, looseUnits: 2 });
});
