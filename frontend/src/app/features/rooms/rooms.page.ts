import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  signal,
  untracked,
} from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { NzAlertModule } from 'ng-zorro-antd/alert';
import { NzButtonModule } from 'ng-zorro-antd/button';
import { NzIconModule } from 'ng-zorro-antd/icon';
import { NzMessageService } from 'ng-zorro-antd/message';
import { NzSpinModule } from 'ng-zorro-antd/spin';
import { firstValueFrom } from 'rxjs';
import { APP_PATHS, roomDetailPath } from '../../core/app-paths';
import { CollectPayment } from '../invoices/collect-payment.service';
import { debtsByRoom } from '../invoices/debts';
import { InvoiceApi } from '../invoices/invoice.api';
import { RoomDebt } from '../invoices/invoice.models';
import { CurrentPropertyStore } from '../properties/current-property.store';
import { PropertyActions } from '../properties/property-actions.service';
import { VndPipe } from '../../shared/money/vnd.pipe';
import { DialogService } from '../../shared/ui/dialog.service';
import { RoomApi } from './room.api';
import { ROOM_STATUS_LABELS, Room, RoomStatus } from './room.models';
import { RoomFormData, RoomFormDialog, RoomFormResult } from './room-form.dialog';
import { groupRoomsByFloor } from './rooms-by-floor';

/** Sơ đồ phòng của cơ sở đang chọn: lưới thẻ phòng theo tầng, màu theo trạng thái. */
@Component({
  selector: 'app-rooms-page',
  imports: [RouterLink, NzAlertModule, NzButtonModule, NzIconModule, NzSpinModule, VndPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './rooms.page.html',
  styleUrl: './rooms.page.scss',
})
export class RoomsPage {
  private readonly api = inject(RoomApi);
  private readonly invoiceApi = inject(InvoiceApi);
  private readonly collectPayment = inject(CollectPayment);
  private readonly dialogs = inject(DialogService);
  private readonly propertyActions = inject(PropertyActions);
  private readonly message = inject(NzMessageService);
  private readonly router = inject(Router);
  protected readonly store = inject(CurrentPropertyStore);

  protected readonly rooms = signal<Room[]>([]);
  protected readonly loading = signal(false);
  protected readonly loadFailed = signal(false);

  protected readonly floors = computed(() => groupRoomsByFloor(this.rooms()));
  protected readonly legend = computed(() =>
    (['EMPTY', 'OCCUPIED', 'MAINTENANCE'] as RoomStatus[]).map((status) => ({
      status,
      label: ROOM_STATUS_LABELS[status],
      count: this.rooms().filter((room) => room.status === status).length,
    })),
  );
  protected readonly statusLabels = ROOM_STATUS_LABELS;
  protected readonly debtsPath = APP_PATHS.debts;

  /** Công nợ theo phòng. Tải thêm để tô đỏ thẻ phòng; lỗi tải nợ không làm hỏng sơ đồ phòng. */
  private readonly debts = signal<RoomDebt[]>([]);
  protected readonly debtMap = computed(() => debtsByRoom(this.debts()));
  protected readonly debtRoomCount = computed(() => this.debtMap().size);
  /** Không tải được công nợ: chỉ hiện cảnh báo nhỏ, sơ đồ phòng vẫn dùng bình thường. */
  protected readonly debtsFailed = signal(false);
  /** Phòng đang tìm hóa đơn để thu tiền (khóa nút để không bấm hai lần). */
  protected readonly collectingRoomId = signal<number | null>(null);

  /** Chỉ dùng để bỏ qua kết quả của lần tải cũ khi người dùng đổi cơ sở giữa chừng. */
  private loadSeq = 0;

  constructor() {
    effect(() => {
      const propertyId = this.store.currentId();
      untracked(() => void this.load(propertyId));
    });
  }

  protected reload(): void {
    void this.load(this.store.currentId());
  }

  /** Nút "Thu tiền" nhanh trên thẻ phòng nợ: mở hóa đơn chưa thu đủ mới nhất của phòng. */
  protected async collect(room: Room): Promise<void> {
    if (this.collectingRoomId() !== null) return;
    this.collectingRoomId.set(room.id);
    try {
      await this.collectPayment.open(room.propertyId, room.id);
    } finally {
      this.collectingRoomId.set(null);
    }
  }

  protected addFirstProperty(): void {
    void this.propertyActions.openForm();
  }

  protected addRoom(): void {
    const floors = this.floors();
    void this.openForm({ defaultFloor: floors.at(-1)?.floor }, 'Thêm phòng');
  }

  /** Chạm vào thẻ phòng để xem chi tiết: hợp đồng, khách và lịch sử. */
  protected openRoom(room: Room): void {
    void this.router.navigateByUrl(roomDetailPath(room.propertyId, room.id));
  }

  private async openForm(extra: Partial<RoomFormData>, title: string): Promise<void> {
    const propertyId = this.store.currentId();
    if (propertyId === null) return;
    const result = await this.dialogs.open<RoomFormData, RoomFormResult>(RoomFormDialog, {
      title,
      data: { propertyId, ...extra },
    });
    if (!result) return;
    this.message.success(result === 'deleted' ? 'Đã xóa phòng' : 'Đã lưu phòng');
    await this.load(propertyId);
  }

  private async load(propertyId: number | null): Promise<void> {
    const seq = ++this.loadSeq;
    this.loadFailed.set(false);
    this.debtsFailed.set(false);
    if (propertyId === null) {
      this.rooms.set([]);
      this.debts.set([]);
      this.loading.set(false);
      return;
    }
    this.loading.set(true);
    try {
      let debtsFailed = false;
      const [page, debts] = await Promise.all([
        firstValueFrom(this.api.list(propertyId)),
        // Công nợ chỉ là thông tin thêm: lỗi thì không báo toast mà hiện cảnh báo nhỏ trên sơ đồ.
        firstValueFrom(this.invoiceApi.debts(propertyId, true)).catch((): RoomDebt[] => {
          debtsFailed = true;
          return [];
        }),
      ]);
      if (seq === this.loadSeq) {
        this.rooms.set(page.content);
        this.debts.set(debts);
        this.debtsFailed.set(debtsFailed);
      }
    } catch {
      // errorInterceptor đã báo lỗi; hiện nút "Thử lại" để người dùng không bị kẹt.
      if (seq === this.loadSeq) this.loadFailed.set(true);
    } finally {
      if (seq === this.loadSeq) this.loading.set(false);
    }
  }
}
