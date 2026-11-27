/**
 * Kiểm tra sơ bộ số điện thoại ở phía giao diện (cho phép khoảng trắng, dấu chấm, gạch ngang).
 * Backend mới là nơi chuẩn hóa và kiểm tra chính thức.
 */
export const PHONE_PATTERN = /^(\+84|0)[\d\s.\-()]{8,}$/;
export const PHONE_ERROR_MESSAGE = 'Số điện thoại chưa đúng, ví dụ 0912345678';
