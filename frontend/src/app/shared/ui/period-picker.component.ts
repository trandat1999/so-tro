import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import { NzButtonModule } from 'ng-zorro-antd/button';
import { NzIconModule } from 'ng-zorro-antd/icon';
import { currentPeriod, formatPeriod, shiftPeriod } from '../date/period';

/**
 * Chọn tháng bằng hai nút mũi tên lớn và nhãn "Tháng 11/2026" ở giữa, dễ bấm trên điện thoại.
 * Không cho chọn tháng trong tương lai (backend từ chối kỳ tương lai).
 */
@Component({
  selector: 'app-period-picker',
  imports: [NzButtonModule, NzIconModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="picker">
      <button
        nz-button
        nzSize="large"
        type="button"
        aria-label="Tháng trước"
        (click)="periodChange.emit(previous())"
      >
        <nz-icon nzType="left" />
      </button>
      <strong class="label" aria-live="polite">{{ label() }}</strong>
      <button
        nz-button
        nzSize="large"
        type="button"
        aria-label="Tháng sau"
        [disabled]="isCurrent()"
        (click)="periodChange.emit(next())"
      >
        <nz-icon nzType="right" />
      </button>
    </div>
  `,
  styles: `
    .picker {
      display: flex;
      align-items: center;
      gap: 8px;
    }
    .label {
      flex: 1;
      min-width: 120px;
      font-size: 18px;
      text-align: center;
    }
  `,
})
export class PeriodPickerComponent {
  readonly period = input.required<string>();
  readonly periodChange = output<string>();

  protected readonly label = computed(() => formatPeriod(this.period()));
  protected readonly previous = computed(() => shiftPeriod(this.period(), -1));
  protected readonly next = computed(() => shiftPeriod(this.period(), 1));
  /** Đang ở tháng hiện tại (hoặc muộn hơn): khóa nút "Tháng sau". */
  protected readonly isCurrent = computed(() => this.period() >= currentPeriod());
}
