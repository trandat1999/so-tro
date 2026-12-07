import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  computed,
  inject,
  signal,
} from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { NzAlertModule } from 'ng-zorro-antd/alert';
import { NzButtonModule } from 'ng-zorro-antd/button';
import { NzIconModule } from 'ng-zorro-antd/icon';
import { NzMessageService } from 'ng-zorro-antd/message';
import { NzSpinModule } from 'ng-zorro-antd/spin';
import { NzTagModule } from 'ng-zorro-antd/tag';
import { firstValueFrom } from 'rxjs';
import { APP_PATHS, editContractPath, newContractPath } from '../../core/app-paths';
import { DisplayDatePipe } from '../../shared/date/display-date.pipe';
import { VndPipe } from '../../shared/money/vnd.pipe';
import { ConfirmService } from '../../shared/ui/confirm.service';
import { DialogService } from '../../shared/ui/dialog.service';
import { ContractApi } from '../contracts/contract.api';
import { CONTRACT_STATUS_LABELS, Contract } from '../contracts/contract.models';
import { EndContractData, EndContractDialog } from '../contracts/end-contract.dialog';
import { CollectPayment } from '../invoices/collect-payment.service';
import { InvoiceApi } from '../invoices/invoice.api';
import { RoomDebt } from '../invoices/invoice.models';
import { RoomApi } from './room.api';
import { ROOM_STATUS_LABELS, Room } from './room.models';
import { RoomServicePricesComponent } from './room-service-prices.component';
import { RoomFormData, RoomFormDialog, RoomFormResult } from './room-form.dialog';

/** Chi tiết phòng: thông tin phòng, hợp đồng đang hiệu lực và lịch sử hợp đồng. */
@Component({
  selector: 'app-room-detail-page',
  imports: [
    RouterLink,
    NzAlertModule,
    NzButtonModule,
    NzIconModule,
    NzSpinModule,
    NzTagModule,
    DisplayDatePipe,
    VndPipe,
    RoomServicePricesComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './room-detail.page.html',
  styleUrl: './room-detail.page.scss',
})
export class RoomDetailPage implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly rooms = inject(RoomApi);
  private readonly contractApi = inject(ContractApi);
  private readonly invoiceApi = inject(InvoiceApi);
  private readonly collectPayment = inject(CollectPayment);
  private readonly dialogs = inject(DialogService);
  private readonly confirm = inject(ConfirmService);
  private readonly message = inject(NzMessageService);

  private readonly propertyId = Number(this.route.snapshot.paramMap.get('propertyId'));
  private readonly roomId = Number(this.route.snapshot.paramMap.get('roomId'));

  protected readonly roomsPath = APP_PATHS.rooms;
  protected readonly statusLabels = ROOM_STATUS_LABELS;
  protected readonly contractStatusLabels = CONTRACT_STATUS_LABELS;

  protected readonly room = signal<Room | null>(null);
  protected readonly contracts = signal<Contract[]>([]);
  protected readonly loading = signal(true);
  protected readonly loadFailed = signal(false);
  /** Công nợ của phòng này (null = không nợ hoặc chưa tải được). */
  protected readonly debt = signal<RoomDebt | null>(null);
  protected readonly collecting = signal(false);

  protected readonly activeContract = computed(
    () => this.contracts().find((contract) => contract.status === 'ACTIVE') ?? null,
  );
  /** Lịch sử chỉ gồm hợp đồng đã kết thúc; hợp đồng đang hiệu lực hiện ở khối riêng phía trên. */
  protected readonly history = computed(() =>
    this.contracts().filter((contract) => contract.status !== 'ACTIVE'),
  );
  protected readonly representative = computed(
    () => this.activeContract()?.tenants.find((tenant) => tenant.representative) ?? null,
  );
  protected readonly otherTenants = computed(
    () => this.activeContract()?.tenants.filter((tenant) => !tenant.representative) ?? [],
  );

  ngOnInit(): void {
    void this.load();
  }

  protected reload(): void {
    void this.load();
  }

  /** Mở hóa đơn chưa thu đủ mới nhất của phòng để ghi nhận thanh toán. */
  protected async collect(): Promise<void> {
    if (this.collecting()) return;
    this.collecting.set(true);
    try {
      await this.collectPayment.open(this.propertyId, this.roomId);
    } finally {
      this.collecting.set(false);
    }
  }

  protected async editRoom(): Promise<void> {
    const room = this.room();
    if (!room) return;
    const result = await this.dialogs.open<RoomFormData, RoomFormResult>(RoomFormDialog, {
      title: `Sửa phòng ${room.code}`,
      data: { propertyId: this.propertyId, room },
    });
    if (result === 'deleted') {
      this.message.success('Đã xóa phòng');
      void this.router.navigateByUrl(APP_PATHS.rooms);
    } else if (result === 'saved') {
      this.message.success('Đã lưu phòng');
      await this.load();
    }
  }

  protected createContract(): void {
    void this.router.navigate([newContractPath()], {
      queryParams: { roomId: this.roomId, propertyId: this.propertyId },
    });
  }

  protected editContract(contract: Contract): void {
    void this.router.navigate([editContractPath(contract.id)], {
      queryParams: { propertyId: this.propertyId },
    });
  }

  protected async endContract(contract: Contract): Promise<void> {
    const ended = await this.dialogs.open<EndContractData, Contract>(EndContractDialog, {
      title: `Kết thúc hợp đồng - Phòng ${contract.roomCode}`,
      data: { contract },
    });
    if (!ended) return;
    this.message.success('Đã kết thúc hợp đồng, phòng đã về trạng thái trống');
    await this.load();
  }

  protected cancelContract(contract: Contract): void {
    this.confirm.confirmDelete({
      title: 'Hủy hợp đồng này?',
      content:
        'Chỉ dùng khi tạo hợp đồng nhầm: hợp đồng sẽ bị xóa khỏi sổ và phòng về trạng thái trống. ' +
        'Nếu khách trả phòng bình thường, hãy chọn "Kết thúc hợp đồng".',
      okText: 'Hủy hợp đồng',
      cancelText: 'Giữ lại',
      action: async () => {
        await firstValueFrom(this.contractApi.delete(contract.id));
        this.message.success('Đã hủy hợp đồng');
        await this.load();
      },
    });
  }

  private async load(): Promise<void> {
    this.loading.set(true);
    this.loadFailed.set(false);
    try {
      const [room, contracts] = await Promise.all([
        firstValueFrom(this.rooms.get(this.propertyId, this.roomId)),
        firstValueFrom(this.contractApi.listByRoom(this.roomId)),
      ]);
      this.room.set(room);
      this.contracts.set(contracts.content);
      void this.loadDebt();
    } catch {
      // errorInterceptor đã báo lỗi; hiện nút "Thử lại" để người dùng không bị kẹt.
      this.loadFailed.set(true);
    } finally {
      this.loading.set(false);
    }
  }

  /** Công nợ chỉ là thông tin thêm: lỗi ở đây không làm hỏng trang chi tiết phòng. */
  private async loadDebt(): Promise<void> {
    try {
      const debts = await firstValueFrom(this.invoiceApi.debts(this.propertyId));
      this.debt.set(debts.find((d) => d.roomId === this.roomId && d.debt > 0) ?? null);
    } catch {
      this.debt.set(null);
    }
  }
}
