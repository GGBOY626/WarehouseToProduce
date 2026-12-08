import type { ProductionTaskMovement, ProductionTaskOutput } from '../types';

export function taskReceiptCartons(output: ProductionTaskOutput, movements: ProductionTaskMovement[]) {
  const items = movements
    .filter(movement => movement.status === 'ACTIVE' && movement.direction === 'PRODUCTION_TO_WAREHOUSE' && !movement.returnMovement)
    .flatMap(movement => movement.items)
    .filter(item => item.productId === output.productId);
  return {
    totalCartons: items.reduce((sum, item) => sum + item.totalCartons, 0),
    tailCartons: items.reduce((sum, item) => sum + item.packaging.reduce((count, spec) => count + (spec.type === 'TAIL' ? spec.cartons : 0), 0), 0),
    looseUnits: items.reduce((sum, item) => sum + item.looseUnits, 0),
  };
}
