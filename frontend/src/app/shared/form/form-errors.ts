import { FormGroup } from '@angular/forms';
import { NzMessageService } from 'ng-zorro-antd/message';
import { toApiError } from '../../core/api/api-error';

/**
 * Đánh dấu mọi trường đã chạm để hiện lỗi kiểm tra dữ liệu, trả về true nếu form hợp lệ.
 * Gọi khi bấm nút lưu.
 */
export function validateForm(form: FormGroup): boolean {
  form.markAllAsTouched();
  Object.values(form.controls).forEach((control) => {
    control.markAsDirty();
    control.updateValueAndValidity({ onlySelf: true });
  });
  return form.valid;
}

/**
 * Đưa lỗi theo trường từ backend ({field, message}) vào đúng ô nhập. Lỗi không có ô tương ứng
 * được hiện bằng thông báo chung để người dùng không bị mất thông tin.
 * Lỗi không có fieldErrors đã được errorInterceptor hiển thị nên không xử lý lại ở đây.
 */
export function applyServerErrors(
  form: FormGroup,
  error: unknown,
  message: NzMessageService,
): void {
  for (const fieldError of toApiError(error).fieldErrors) {
    const control = form.get(fieldError.field);
    if (control) {
      control.setErrors({ server: fieldError.message });
      control.markAsDirty();
      control.markAsTouched();
    } else {
      message.error(fieldError.message);
    }
  }
}
