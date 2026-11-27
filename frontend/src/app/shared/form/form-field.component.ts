import { ChangeDetectionStrategy, Component, computed, effect, input, signal } from '@angular/core';
import { AbstractControl, ValidationErrors } from '@angular/forms';
import { NzFormModule } from 'ng-zorro-antd/form';

/**
 * Một dòng của form: nhãn + ô nhập (đặt bên trong) + lỗi hiển thị ngay dưới ô.
 * Lỗi lấy từ validator của Angular hoặc từ backend (khóa "server" do applyServerErrors đặt).
 */
@Component({
  selector: 'app-form-field',
  imports: [NzFormModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <nz-form-item>
      <nz-form-label [nzRequired]="required()" nzNoColon>{{ label() }}</nz-form-label>
      <nz-form-control
        [nzValidateStatus]="control()"
        [nzErrorTip]="errorMessage()"
        [nzExtra]="hint()"
      >
        <ng-content />
      </nz-form-control>
    </nz-form-item>
  `,
})
export class FormFieldComponent {
  readonly label = input.required<string>();
  readonly control = input.required<AbstractControl>();
  readonly required = input(false);
  readonly hint = input<string>();
  /** Thông báo khi giá trị không đúng định dạng (validator pattern). */
  readonly patternMessage = input('Giá trị không hợp lệ');

  /** Control không phải signal, nên cần nhắc component tính lại thông báo khi trạng thái đổi. */
  private readonly version = signal(0);

  protected readonly errorMessage = computed(() => {
    this.version();
    return this.messageFor(this.control().errors);
  });

  constructor() {
    effect((onCleanup) => {
      const subscription = this.control().events.subscribe(() => this.version.update((v) => v + 1));
      onCleanup(() => subscription.unsubscribe());
    });
  }

  private messageFor(errors: ValidationErrors | null): string {
    if (!errors) return '';
    if (typeof errors['server'] === 'string') return errors['server'];
    // Validator tự viết có thể đưa sẵn thông báo tiếng Việt vào khóa "message".
    if (typeof errors['message'] === 'string') return errors['message'];
    if (errors['required']) return `Vui lòng nhập ${this.label().toLowerCase()}`;
    if (errors['minlength']) return `Tối thiểu ${errors['minlength'].requiredLength} ký tự`;
    if (errors['maxlength']) return `Tối đa ${errors['maxlength'].requiredLength} ký tự`;
    if (errors['min']) return `Giá trị nhỏ nhất là ${errors['min'].min}`;
    if (errors['max']) return `Giá trị lớn nhất là ${errors['max'].max}`;
    if (errors['pattern']) return this.patternMessage();
    return 'Giá trị không hợp lệ';
  }
}
