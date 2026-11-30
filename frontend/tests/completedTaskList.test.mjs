import { test } from 'node:test';
import assert from 'node:assert/strict';
import { completedTaskPrimaryMaterial, completedTaskProductionPercent, completedTaskTime, searchCompletedTasks, sortCompletedTasks } from '../src/utils/completedTaskList.ts';

const task = (id, overrides = {}) => ({
  id,
  name: `Production ${id}`,
  status: 'COMPLETED',
  createdAt: '2026-10-01T00:00:00Z',
  updatedAt: '2026-10-20T00:00:00Z',
  movements: [],
  targets: [],
  output: {
    productId: 2,
    productName: '关节饮',
    materialCode: 'QA-F',
    baseUnit: '盒',
    targetQuantity: 100,
    receivedQuantity: 100,
    progressPercent: 100,
    unknownQuantityCount: 0,
    quantityBasis: 'BOX',
    primaryMaterialProductId: 1,
    primaryMaterialName: '主料甲',
    primaryMaterialUnit: 'kg',
    netIssuedQuantity: 85,
    productionPercent: 92.5,
    provisional: false,
  },
  ...overrides,
});

test('completed tasks sort by the latest active finished receipt, then task ID', () => {
  const older = task(9, { movements: [{ direction: 'PRODUCTION_TO_WAREHOUSE', returnMovement: false, status: 'ACTIVE', movementTime: '2026-10-19T10:00:00Z' }] });
  const newer = task(2, { movements: [{ direction: 'PRODUCTION_TO_WAREHOUSE', returnMovement: false, status: 'ACTIVE', movementTime: '2026-10-20T10:00:00Z' }] });
  const returned = task(3, { movements: [{ direction: 'PRODUCTION_TO_WAREHOUSE', returnMovement: true, status: 'ACTIVE', movementTime: '2026-10-30T10:00:00Z' }] });
  assert.deepEqual(sortCompletedTasks([older, returned, newer]).map(value => value.id), [2, 3, 9]);
  assert.equal(completedTaskTime(returned), returned.updatedAt);
});

test('single-character substring search matches task, finished product, material and visible date', () => {
  const taskA = task(1, { name: '小绿芯第六批' });
  const taskB = task(2, { output: { ...task(2).output, primaryMaterialName: '关节饮主料' } });
  const taskC = task(3, { endDate: '2026-10-18' });
  assert.deepEqual(searchCompletedTasks([taskA, taskB, taskC], '六').map(value => value.id), [1]);
  assert.deepEqual(searchCompletedTasks([taskB], '关节').map(value => value.id), [2]);
  assert.deepEqual(searchCompletedTasks([taskC], '2026').map(value => value.id), [3]);
  assert.deepEqual(searchCompletedTasks([taskA, taskB], '  '), [taskA, taskB]);
});

test('primary material summary falls back to the configured material target', () => {
  const completed = task(1, {
    output: { ...task(1).output, primaryMaterialName: '', primaryMaterialUnit: '', netIssuedQuantity: null },
    targets: [{ productId: 1, productName: '主料乙', baseUnit: '个', issuedQuantity: 4200 }],
  });
  assert.deepEqual(completedTaskPrimaryMaterial(completed), { name: '主料乙', quantity: 4200, unit: '个' });
});

test('production completion uses output production percentage when available', () => {
  assert.equal(completedTaskProductionPercent(task(1)), 92.5);
  assert.equal(completedTaskProductionPercent(task(2, { output: { ...task(2).output, quantityBasis: null } })), 100);
  assert.equal(completedTaskProductionPercent(task(3, { output: undefined })), null);
});
