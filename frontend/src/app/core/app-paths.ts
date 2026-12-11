/** Đường dẫn của các màn hình chính (tiếng Việt không dấu), dùng chung để tránh gõ lặp chuỗi. */
export const APP_PATHS = {
  /** Trang chủ: Tổng quan. */
  home: '/',
  login: '/dang-nhap',
  register: '/dang-ky',
  forgotPassword: '/quen-mat-khau',
  terms: '/dieu-khoan',
  privacy: '/chinh-sach',
  rooms: '/phong',
  meters: '/chot-so',
  invoices: '/hoa-don',
  debts: '/cong-no',
  tenants: '/khach-thue',
  settings: '/cai-dat',
  adminLogin: '/quan-tri/dang-nhap',
  adminHome: '/quan-tri',
  adminOwners: '/quan-tri/chu-tro',
} as const;

export function adminOwnerPath(ownerId: number): string {
  return `/quan-tri/chu-tro/${ownerId}`;
}

/** Chi tiết một phòng: /co-so/:propertyId/phong/:roomId */
export function roomDetailPath(propertyId: number, roomId: number): string {
  return `/co-so/${propertyId}/phong/${roomId}`;
}

/** Form tạo hợp đồng cho một phòng. propertyId để biết quay lại đúng trang chi tiết phòng. */
export function newContractPath(): string {
  return '/hop-dong/moi';
}

export function editContractPath(contractId: number): string {
  return `/hop-dong/${contractId}/sua`;
}

/** Chi tiết một hóa đơn: /hoa-don/:id */
export function invoiceDetailPath(invoiceId: number): string {
  return `${APP_PATHS.invoices}/${invoiceId}`;
}

/** Đường dẫn công khai để gửi cho khách thuê xem hóa đơn: {origin}/xem-hoa-don/{token}. */
export function publicInvoicePath(token: string): string {
  return `/xem-hoa-don/${encodeURIComponent(token)}`;
}
