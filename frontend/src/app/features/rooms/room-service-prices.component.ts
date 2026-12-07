import { ChangeDetectionStrategy, Component, OnInit, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { NzAlertModule } from 'ng-zorro-antd/alert';
import { NzButtonModule } from 'ng-zorro-antd/button';
import { NzInputNumberModule } from 'ng-zorro-antd/input-number';
import { NzMessageService } from 'ng-zorro-antd/message';
import { NzSpinModule } from 'ng-zorro-antd/spin';
import { NzTagModule } from 'ng-zorro-antd/tag';
import { firstValueFrom } from 'rxjs';
import { VndPipe } from '../../shared/money/vnd.pipe';
import { vndInputFormatter, vndInputParser } from '../../shared/money/vnd';
import { RoomServicePrice } from './room-service-price.models';
import { RoomServicePriceApi } from './room-service-price.api';

interface PriceDraft {
  serviceId: number;
  name: string;
  unit: string;
  defaultPrice: number;
  unitPrice: number | null;
}

/** Giá điện, nước và dịch vụ của riêng phòng. Để trống nghĩa là dùng giá của nhà. */
@Component({
  selector: 'app-room-service-prices',
  imports: [FormsModule, NzAlertModule, NzButtonModule, NzInputNumberModule, NzSpinModule, NzTagModule, VndPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './room-service-prices.component.html',
  styleUrl: './room-service-prices.component.scss',
})
export class RoomServicePricesComponent implements OnInit {
  private readonly api = inject(RoomServicePriceApi);
  private readonly message = inject(NzMessageService);

  readonly propertyId = input.required<number>();
  readonly roomId = input.required<number>();

  protected readonly rows = signal<PriceDraft[]>([]);
  protected readonly loading = signal(true);
  protected readonly loadFailed = signal(false);
  protected readonly saving = signal(false);
  protected readonly formatter = vndInputFormatter;
  protected readonly parser = vndInputParser;

  ngOnInit(): void {
    void this.load();
  }

  protected reload(): void {
    void this.load();
  }

  protected setPrice(serviceId: number, unitPrice: number | null): void {
    this.rows.update((rows) =>
      rows.map((row) => (row.serviceId === serviceId ? { ...row, unitPrice } : row)),
    );
  }

  protected useHousePrice(serviceId: number): void {
    this.rows.update((rows) =>
      rows.map((row) =>
        row.serviceId === serviceId ? { ...row, unitPrice: row.defaultPrice } : row,
      ),
    );
  }

  protected isCustom(row: PriceDraft): boolean {
    return row.unitPrice !== null && row.unitPrice !== row.defaultPrice;
  }

  protected get canSave(): boolean {
    return (
      !this.saving() &&
      this.rows().length > 0 &&
      this.rows().every((row) => row.unitPrice !== null && Number.isInteger(row.unitPrice) && row.unitPrice >= 0)
    );
  }

  protected async save(): Promise<void> {
    if (!this.canSave || this.saving()) return;
    const prices = this.rows()
      .filter((row) => row.unitPrice !== row.defaultPrice)
      .map((row) => ({ serviceId: row.serviceId, unitPrice: row.unitPrice as number }));
    this.saving.set(true);
    try {
      const saved = await firstValueFrom(
        this.api.replace(this.propertyId(), this.roomId(), { prices }),
      );
      this.rows.set(saved.map(toDraft));
      this.message.success('Đã lưu giá phòng');
    } catch {
      // errorInterceptor đã báo lỗi.
    } finally {
      this.saving.set(false);
    }
  }

  private async load(): Promise<void> {
    this.loading.set(true);
    this.loadFailed.set(false);
    try {
      const prices = await firstValueFrom(this.api.list(this.propertyId(), this.roomId()));
      this.rows.set(prices.map(toDraft));
    } catch {
      this.loadFailed.set(true);
    } finally {
      this.loading.set(false);
    }
  }
}

function toDraft(price: RoomServicePrice): PriceDraft {
  return {
    serviceId: price.serviceId,
    name: price.name,
    unit: price.unit,
    defaultPrice: price.defaultPrice,
    unitPrice: price.unitPrice,
  };
}
