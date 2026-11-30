import type { ProductionTask } from '../types';

function completedReceiptTime(task: ProductionTask): string | null {
  return task.movements
    .filter(movement => movement.status === 'ACTIVE' && movement.direction === 'PRODUCTION_TO_WAREHOUSE' && !movement.returnMovement)
    .map(movement => movement.movementTime)
    .filter(value => Number.isFinite(Date.parse(value)))
    .sort((a, b) => Date.parse(b) - Date.parse(a))[0] ?? null;
}

export function completedTaskTime(task: ProductionTask): string | null {
  return completedReceiptTime(task)
    ?? (task.endDate ? `${task.endDate}T00:00:00` : null)
    ?? task.updatedAt
    ?? task.createdAt
    ?? null;
}

export function completedTaskTimeLabel(task: ProductionTask): string {
  const receiptTime = completedReceiptTime(task);
  if (receiptTime) return receiptTime;
  if (task.endDate) return task.endDate;
  return task.updatedAt || task.createdAt || '';
}

export function sortCompletedTasks(tasks: ProductionTask[]): ProductionTask[] {
  return [...tasks].sort((a, b) => {
    const timeDifference = Date.parse(completedTaskTime(b) ?? '') - Date.parse(completedTaskTime(a) ?? '');
    return (Number.isNaN(timeDifference) ? 0 : timeDifference) || b.id - a.id;
  });
}

export function searchCompletedTasks(tasks: ProductionTask[], query: string): ProductionTask[] {
  const normalizedQuery = query.trim().normalize('NFKC').toLocaleLowerCase();
  if (!normalizedQuery) return tasks;
  return tasks.filter(task => [
    task.name,
    task.output?.productName,
    task.output?.primaryMaterialName,
    completedTaskTimeLabel(task),
  ].some(value => value?.normalize('NFKC').toLocaleLowerCase().includes(normalizedQuery)));
}

export function completedTaskPrimaryMaterial(task: ProductionTask) {
  const output = task.output;
  if (!output) return null;
  const primaryTarget = output.primaryMaterialProductId == null
    ? undefined
    : task.targets.find(target => target.productId === output.primaryMaterialProductId);
  const name = output.primaryMaterialName || primaryTarget?.productName;
  if (!name) return null;
  return {
    name,
    quantity: output.netIssuedQuantity ?? primaryTarget?.issuedQuantity ?? null,
    unit: output.primaryMaterialUnit || primaryTarget?.baseUnit || '',
  };
}

export function completedTaskProductionPercent(task: ProductionTask): number | null {
  if (!task.output) return null;
  return task.output.quantityBasis
    ? task.output.productionPercent ?? null
    : task.output.progressPercent ?? null;
}
