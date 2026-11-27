import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { NzButtonModule } from 'ng-zorro-antd/button';

/** Hàng nút cuối dialog: Hủy và Lưu (nút lớn). Phần tử thêm (ví dụ nút Xóa) đặt ở bên trái. */
@Component({
  selector: 'app-dialog-actions',
  imports: [NzButtonModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="actions">
      <div class="extra"><ng-content /></div>
      <button nz-button nzSize="large" type="button" (click)="cancelled.emit()">Hủy</button>
      <button
        nz-button
        nzType="primary"
        nzSize="large"
        type="submit"
        [nzLoading]="saving()"
        [disabled]="saveDisabled()"
      >
        {{ saveText() }}
      </button>
    </div>
  `,
  styles: `
    .actions {
      display: flex;
      align-items: center;
      gap: 8px;
      margin-top: 8px;
    }
    .extra {
      flex: 1;
    }
  `,
})
export class DialogActionsComponent {
  readonly saving = input(false);
  readonly saveText = input('Lưu');
  readonly saveDisabled = input(false);
  readonly cancelled = output<void>();
}
