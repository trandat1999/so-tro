export type ServiceType = 'ELECTRIC' | 'WATER' | 'FIXED' | 'PER_PERSON';

export interface ServiceItem {
  id: number;
  propertyId: number;
  name: string;
  type: ServiceType;
  unit: string;
  unitPrice: number;
}

export interface ServiceCreateRequest {
  propertyId: number;
  name: string;
  type: ServiceType;
  unit: string;
  unitPrice: number;
}

export interface ServiceUpdateRequest {
  name: string;
  unit: string;
  unitPrice: number;
}

export const SERVICE_TYPE_LABELS: Record<ServiceType, string> = {
  ELECTRIC: 'Điện',
  WATER: 'Nước',
  FIXED: 'Cố định theo phòng',
  PER_PERSON: 'Theo đầu người',
};

/** Loại chủ trọ được tự thêm; điện và nước đã có sẵn khi tạo cơ sở (mỗi cơ sở chỉ một loại). */
export const ADDABLE_SERVICE_TYPES: ServiceType[] = ['FIXED', 'PER_PERSON'];

export const DEFAULT_UNIT_BY_TYPE: Record<ServiceType, string> = {
  ELECTRIC: 'kWh',
  WATER: 'm³',
  FIXED: 'phòng',
  PER_PERSON: 'người',
};
