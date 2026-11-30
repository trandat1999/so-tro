/** Ngân hàng được hỗ trợ tạo mã QR tự động (GET /banks). `name` là tên ngắn lưu vào `bankName`. */
export interface Bank {
  name: string;
  fullName: string;
}
