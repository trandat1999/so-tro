/** Kết quả phân trang chuẩn của backend. */
export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

/** Kích thước trang lớn nhất backend cho phép; đủ cho danh sách cơ sở/phòng của một chủ trọ nhỏ. */
export const MAX_PAGE_SIZE = 200;
