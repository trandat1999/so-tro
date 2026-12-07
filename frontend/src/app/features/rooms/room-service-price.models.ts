import { ServiceType } from '../settings/services/service.models';

/** Giá một dịch vụ trên một phòng. `defaultPrice` là giá của nhà. */
export interface RoomServicePrice {
  serviceId: number;
  name: string;
  type: ServiceType;
  unit: string;
  defaultPrice: number;
  unitPrice: number;
  overridden: boolean;
}

export interface RoomServicePriceUpdate {
  prices: { serviceId: number; unitPrice: number }[];
}
