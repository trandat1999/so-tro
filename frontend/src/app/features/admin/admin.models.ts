export interface AdminRoomCounts {
  empty: number;
  occupied: number;
  maintenance: number;
}

export interface AdminMonthTotal {
  period: string;
  billedTotal: number;
  paidTotal: number;
  outstandingTotal: number;
}

export interface AdminSummary {
  ownerCount: number;
  ownersJoinedThisMonth: number;
  disabledOwnerCount: number;
  propertyCount: number;
  rooms: AdminRoomCounts;
  activeContractCount: number;
  tenantCount: number;
  period: string;
  billedTotal: number;
  paidTotal: number;
  outstandingTotal: number;
  months: AdminMonthTotal[];
}

export interface AdminOwnerSummary {
  id: number;
  name: string;
  phone: string;
  createdAt: string;
  disabledAt: string | null;
  privacyAcceptedAt: string | null;
  privacyPolicyVersion: string | null;
  lastSessionAt: string | null;
  propertyCount: number;
  roomCount: number;
  occupiedRoomCount: number;
  activeContractCount: number;
  tenantCount: number;
  billedTotal: number;
  paidTotal: number;
  outstandingTotal: number;
}

export interface AdminPropertySummary {
  id: number;
  name: string;
  address: string | null;
  bankName: string | null;
  bankAccountMasked: string | null;
  roomCount: number;
  occupiedRoomCount: number;
}

export interface AdminOwnerDetail {
  owner: AdminOwnerSummary;
  properties: AdminPropertySummary[];
}

export interface AdminPage<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}
