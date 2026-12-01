export type Direction = "WAREHOUSE_TO_PRODUCTION" | "PRODUCTION_TO_WAREHOUSE";
export type ProductUsage = Direction;
export type ProductMaterialCategory = "PRIMARY" | "OUTER_BOX" | "LINER" | "INNER_BOX" | "OTHER";
export type MovementStatus = "ACTIVE" | "VOID";
export type ProductionTaskStatus = "PREVIEW" | "PREPARING" | "IN_PROGRESS" | "COMPLETED" | "CANCELLED";
export type IssueType =
  | "MISSING_LABEL"
  | "WRONG_LABEL"
  | "DAMAGED_CARTON"
  | "QUANTITY_MISMATCH"
  | "PACKAGING_ISSUE"
  | "OTHER";
export interface BoxPacking { boxesPerCarton: number; unitsPerBox: number; cartonsPerPallet?: number | null }
export interface Product {
  boxPackings?: BoxPacking[];
  id: number;
  name: string;
  materialCode: string;
  materialCodes?: string[];
  sku?: string;
  materialBatch?: string;
  materialBatches?: string[];
  productionNumbers?: string[];
  defaultUnitsPerCarton?: number;
  cartonSpecs?: number[];
  baseUnit?: string;
  quantityUnknown: boolean;
  movementDirection?: ProductUsage;
  materialCategory?: ProductMaterialCategory;
  active: boolean;
  duplicateName?: boolean;
}
export interface ProductionRecipeItem {
  productId: number;
  productName: string;
  materialCode: string;
  baseUnit: string;
  materialCategory: ProductMaterialCategory;
  quantityPerOutput: number;
  primary: boolean;
}
export interface ProductionRecipe {
  id: number;
  outputProductId: number;
  outputProductName: string;
  name: string;
  primaryMaterialProductId: number;
  items: ProductionRecipeItem[];
}
export interface ProductionRecipeInput {
  name: string;
  primaryMaterialProductId: number;
  items: { productId: number; quantityPerOutput: number }[];
}
export interface Person {
  id: number;
  name: string;
  remarks?: string;
  active: boolean;
}
export interface IssueInput {
  type: IssueType;
  description?: string;
}
export interface ItemInput {
  boxesPerCarton?: number | null;
  unitsPerBox?: number | null;
  tailBoxesPerCarton?: number | null;
  id?: number;
  unitsPerCarton?: number | null;
  tailCartons: number;
  tailUnitsPerCarton?: number | null;
  productId?: number;
  product?: Product;
  batchNo: string;
  materialBatch?: string | null;
  materialBatches?: string[]; materialCodes?: string[]; productionNumbers?: string[];
  productionNumber?: string | null;
  sku?: string | null;
  subBatch?: string | null;
  fullCartons: number;
  wholePallets?: number;
  tailCountTouched?: boolean;
  tailSectionOpen?: boolean;
  looseUnits: number;
  totalUnits?: number;
  quantityUnknown: boolean;
  remarks: string;
  issues: IssueInput[];
  manualTotal: boolean;
}
export interface MovementDraft {
  idempotencyKey: string;
  direction: Direction;
  movementTime: string;
  senderPersonId?: number;
  receiverPersonId?: number;
  manufactureLot: string;
  returnMovement: boolean;
  productionTaskId?: number;
  palletNo?: number;
  palletCount?: number;
  remarks: string;
  items: ItemInput[];
}
export interface Photo {
  id: number;
  url: string;
  originalName: string;
  mimeType: string;
  fileSize: number;
  width: number;
  height: number;
  createdAt: string;
}
export interface MovementItem {
  boxesPerCarton?: number | null;
  unitsPerBox?: number | null;
  tailCartons: number;
  tailUnitsPerCarton?: number | null;
  totalCartons: number;
  id: number;
  productId: number;
  productName: string;
  sku?: string;
  unitsPerCarton?: number;
  baseUnit: string;
  batchNo: string;
  materialBatch?: string | null;
  productionNumber?: string | null;
  subBatch?: string | null;
  fullCartons: number;
  looseUnits: number;
  calculatedTotalUnits?: number;
  totalUnits?: number;
  totalUnitsOverridden: boolean;
  quantityUnknown: boolean;
  remarks?: string;
  issues: { id: number; type: IssueType; description?: string }[];
}
export interface MovementListItem extends MaterialSummary { id:number; sku?:string | null; quantityUnknown:boolean }
export interface MovementDetail {
  materials: (MaterialSummary & { id: number; unknownItemCount: number })[];
  id: number;
  recordNo: string;
  direction: Direction;
  movementTime: string;
  senderPersonId: number;
  senderName: string;
  receiverPersonId: number;
  receiverName: string;
  manufactureLot?: string;
  returnMovement: boolean;
  finished: boolean;
  productionTaskId?: number;
  productionTaskName?: string;
  palletNo?: number | null;
  palletCount?: number | null;
  totalCartons: number;
  remarks?: string;
  status: MovementStatus;
  voidReason?: string;
  items: MovementItem[];
  photos: Photo[];
  hasIssues: boolean;
  missingPhoto: boolean;
  createdAt: string;
  updatedAt: string;
}
export interface TaskMovementMaterial {
  productId: number; productName: string; materialCode: string; materialBatch?: string; subBatch?: string;
  baseUnit: string; totalCartons: number; totalQuantity: number; unknownQuantityCount: number; looseUnits: number; packaging: Packaging[]; totalBoxes?: number | null;
}
export interface ProductionTaskMovement {
  items: TaskMovementMaterial[];
  id: number; recordNo: string; direction: Direction; returnMovement: boolean; movementTime: string;
  totalCartons: number; totalQuantity: number; productNames: string[]; status: MovementStatus; unknownQuantityCount: number; quantityUnit?: string;
}
export interface TaskBatchQuantity {
  materialBatch?: string | null; subBatch?: string | null; issuedQuantity: number; returnedQuantity: number; netQuantity: number; unknownQuantityCount: number;
}
export interface TaskMaterialSelection { productId: number; materialBatches?: string[]; materialCodes?: string[]; productionNumbers?: string[] }
export interface ProductionTaskOutput extends TaskMaterialSelection {
  cartonsPerPallet?: number | null;
  boxesPerCarton?: number | null; unitsPerBox?: number | null; quantityBasis?: 'BOX' | 'UNIT' | null;
  primaryMaterialProductId?: number | null; primaryMaterialName?: string; primaryMaterialUnit?: string; netIssuedQuantity?: number | null;
  producedQuantity?: number | null; receivedBoxes?: number | null; productionPercent?: number | null; lossPercent?: number | null; provisional: boolean;
  materialBatch?: string | null;
  productId: number; productName: string; materialCode: string; baseUnit: string;
  targetQuantity: number; receivedQuantity: number; progressPercent: number; unknownQuantityCount: number;
}
export interface ProductionTaskOption {
  targets?: TaskMaterialSelection[]; output?: TaskMaterialSelection;
  name: string; id: number; productName: string; batchNo?: string | null; productBatch?: string | null; status: ProductionTaskStatus;
  outputProductId?: number | null; outputBoxesPerCarton?: number | null; outputUnitsPerBox?: number | null;
  outputQuantityBasis?: 'BOX' | 'UNIT' | null; outputCartonUnits?: number | null;
  outputCartonsPerPallet?: number | null; outputPrimaryMaterialUnit?: string | null; nextPalletNo: number;
}
export interface ProductionTask {
  forecast?: FinishedReceiptForecast;
  name: string;
  id: number; productId: number; productName: string; baseUnit?: string; targetQuantity: number;
  plannedDate: string; batchNo?: string | null; status: ProductionTaskStatus; remarks?: string;
  orderNo?: string | null; feishuNo?: string | null; plannedQuantity?: number | null; productBatch?: string | null;
  completedQuantity: number; progressPercent: number; issueMovementCount: number; returnMovementCount: number;
  movements: ProductionTaskMovement[]; createdAt: string; updatedAt: string;
  startDate?: string | null; endDate?: string | null;
  targets: ProductionTaskTarget[];
  output?: ProductionTaskOutput;
  photos?: Photo[];
  primaryMaterialProductId?: number | null;
  primaryMaterialName?: string | null;
  primaryMaterialUnit?: string | null;
  primaryCartonsPerPallet?: number | null;
}
export interface ProductionDailyReport {
  id: number; taskId: number; reportDate: string; productName: string;
  groupACartons: number; groupBCartons: number; totalCartons: number; updatedAt: string;
}
export interface PackedQuantity { cartons: string; boxes: string; units: string; fraction: string | null; pallets: string | null; palletCartons: string | null }
export interface FinishedReceiptForecast {
  status: 'READY' | 'NEEDS_CONFIGURATION' | 'NEEDS_REVIEW'; messages: string[];
  knownReceivedQuantity: string; expected: PackedQuantity | null; received: PackedQuantity | null;
  remaining: PackedQuantity | null; excess: PackedQuantity | null; progressPercent: number | null; receivedIncomplete: boolean;
}
export interface ProductionTaskTarget {
  batches?: TaskBatchQuantity[];
  materialBatch?: string | null;
  productId: number; productName: string; materialCode: string; baseUnit?: string;
  targetQuantity: number; completedQuantity: number; progressPercent: number; shortageCartonSize?: number | null;
  issuedQuantity: number; returnedQuantity: number; shortageQuantity: number;
  unknownQuantityCount: number; materialTarget: boolean; estimatedUsedQuantity?: number | null;
  materialBatches?: string[]; materialCodes?: string[]; productionNumbers?: string[];
  theoreticalUsedQuantity?: number | null; theoreticalReturnQuantity?: number | null;
  found: boolean; foundLocation?: string | null;
}
export interface Packaging { type: 'FULL' | 'TAIL'; unitsPerCarton: number | null; cartons: number }
export interface MaterialSummary {
  totalBoxes?: number | null;
  tailCartons: number;
  totalCartons: number;
  packaging: Packaging[];
  productName: string;
  materialCode: string;
  materialBatch?: string | null;
  subBatch?: string | null;
  baseUnit: string;
  fullCartons: number;
  looseUnits: number;
  totalQuantity?: number | null;
}
export interface MovementSummary {
  productionTaskId?: number;
  productionTaskName?: string;
  palletNo?: number | null;
  palletCount?: number | null;
  id: number;
  recordNo: string;
  direction: Direction;
  movementTime: string;
  senderName: string;
  receiverName: string;
  returnMovement: boolean;
  finished: boolean;
  totalCartons: number;
  totalQuantity: number;
  status: MovementStatus;
  productNames: string[];
  itemCount: number;
  photoCount: number;
  hasIssues: boolean;
  hasUnknownQuantity: boolean;
  primaryPalletProgress?: string | null;
  items: MovementListItem[];
}
export interface MovementPage {
  content: MovementSummary[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}
export interface TodayStats {
  totalCartons: number;
  totalQuantity: number;
  unknownItemCount: number;
  products: { productName: string; fullCartons: number; totalQuantity: number; unknownItemCount: number }[];
}
export interface QueryStats {
  directions: {
    direction: Direction;
    totalCartons: number;
    totalQuantity: number;
    unknownItemCount: number;
    totalPallets: number;
    products: (MaterialSummary & { totalQuantity: number; unknownItemCount: number; movements: StatMovement[] })[];
  }[];
}
export interface StatMovement {
  tailCartons: number;
  totalCartons: number;
  packaging: Packaging[];
  looseUnits: number;
  returnMovement: boolean;
  photoCount: number;
  id: number;
  recordNo: string;
  movementTime: string;
  direction: Direction;
  senderName: string;
  receiverName: string;
  fullCartons: number;
  totalQuantity: number;
  unknownItemCount: number;
  palletNo?: number | null;
  palletCount?: number | null;
}
