import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  signal,
  untracked,
} from '@angular/core';
import { Router } from '@angular/router';
import { NzAlertModule } from 'ng-zorro-antd/alert';
import { NzButtonModule } from 'ng-zorro-antd/button';
import { NzIconModule } from 'ng-zorro-antd/icon';
import { NzMessageService } from 'ng-zorro-antd/message';
import { NzSpinModule } from 'ng-zorro-antd/spin';
import { firstValueFrom } from 'rxjs';
import { roomDetailPath } from '../../core/app-paths';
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
  imports: [NzAlertModule, NzButtonModule, NzIconModule, NzSpinModule, VndPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './rooms.page.html',
  styleUrl: './rooms.page.scss',
})
export class RoomsPage {
  private readonly api = inject(RoomApi);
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
    if (propertyId === null) {
      this.rooms.set([]);
      this.loading.set(false);
      return;
    }
    this.loading.set(true);
    try {
      const page = await firstValueFrom(this.api.list(propertyId));
      if (seq === this.loadSeq) this.rooms.set(page.content);
    } catch {
      // errorInterceptor đã báo lỗi; hiện nút "Thử lại" để người dùng không bị kẹt.
      if (seq === this.loadSeq) this.loadFailed.set(true);
    } finally {
      if (seq === this.loadSeq) this.loading.set(false);
    }
  }
}
