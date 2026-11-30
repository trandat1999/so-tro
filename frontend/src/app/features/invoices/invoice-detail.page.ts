import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { NzAlertModule } from 'ng-zorro-antd/alert';
import { NzButtonModule } from 'ng-zorro-antd/button';
import { NzIconModule } from 'ng-zorro-antd/icon';
import { NzMessageService } from 'ng-zorro-antd/message';
import { NzSpinModule } from 'ng-zorro-antd/spin';
import { NzTagModule } from 'ng-zorro-antd/tag';
import { firstValueFrom } from 'rxjs';
import { APP_PATHS } from '../../core/app-paths';
import { ShareService } from '../../shared/share/share.service';
import { invoiceSharePayload } from '../../shared/share/invoice-share';
import { publicInvoiceUrl } from '../../shared/share/share';
import { DisplayDatePipe } from '../../shared/date/display-date.pipe';
import { formatDisplayDateTime } from '../../shared/date/dates';
import { formatPeriod } from '../../shared/date/period';
import { formatVnd } from '../../shared/money/vnd';
import { VndPipe } from '../../shared/money/vnd.pipe';
import { ConfirmService } from '../../shared/ui/confirm.service';
import { DialogService } from '../../shared/ui/dialog.service';
import { PaymentApi } from '../payments/payment.api';
import { PAYMENT_METHOD_LABELS, Payment } from '../payments/payment.models';
import { RecordPaymentData, RecordPaymentDialog } from '../payments/record-payment.dialog';
import { InvoiceApi } from './invoice.api';
import { carriedOverLabel, isDebtCarriedOver } from './carried-over';
import { INVOICE_STATUS_COLORS, INVOICE_STATUS_LABELS, InvoiceDetail } from './invoice.models';
import { lineMath, lineTypeLabel } from './invoice-lines';

/** Chi tiết một hóa đơn: các khoản, tổng tiền, đã thu, còn nợ và lịch sử thu tiền. */
@Component({
  selector: 'app-invoice-detail-page',
  imports: [
    RouterLink,
    NzAlertModule,
    NzButtonModule,
    NzIconModule,
    NzSpinModule,
    NzTagModule,
    DisplayDatePipe,
    VndPipe,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './invoice-detail.page.html',
  styleUrl: './invoice-detail.page.scss',
})
export class InvoiceDetailPage implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly api = inject(InvoiceApi);
  private readonly paymentApi = inject(PaymentApi);
  private readonly dialogs = inject(DialogService);
  private readonly confirm = inject(ConfirmService);
  private readonly message = inject(NzMessageService);
  private readonly sharing = inject(ShareService);

  private readonly invoiceId = Number(this.route.snapshot.paramMap.get('id'));

  protected readonly invoicesPath = APP_PATHS.invoices;
  protected readonly statusLabels = INVOICE_STATUS_LABELS;
  protected readonly statusColors = INVOICE_STATUS_COLORS;
  protected readonly methodLabels = PAYMENT_METHOD_LABELS;
  protected readonly formatPeriod = formatPeriod;
  protected readonly carriedOverLabel = carriedOverLabel;
  protected readonly isCarried = isDebtCarriedOver;
  protected readonly formatDateTime = formatDisplayDateTime;
  protected readonly lineTypeLabel = lineTypeLabel;
  protected readonly lineMath = lineMath;

  protected readonly invoice = signal<InvoiceDetail | null>(null);
  protected readonly payments = signal<Payment[]>([]);
  protected readonly loading = signal(true);
  protected readonly loadFailed = signal(false);

  ngOnInit(): void {
    void this.load();
  }

  protected reload(): void {
    void this.load();
  }

  /** Mở hộp thoại thu tiền; thu xong thì tải lại hóa đơn để thấy số đã thu và còn nợ mới. */
  protected async recordPayment(invoice: InvoiceDetail): Promise<void> {
    const payment = await this.dialogs.open<RecordPaymentData, Payment>(RecordPaymentDialog, {
      title: `Ghi nhận thanh toán - Phòng ${invoice.roomCode}`,
      data: {
        invoiceId: invoice.id,
        roomCode: invoice.roomCode,
        periodLabel: formatPeriod(invoice.period),
        outstanding: invoice.outstanding,
      },
    });
    if (!payment) return;
    this.message.success(`Đã ghi nhận thu ${formatVnd(payment.amount)}`);
    await this.load();
  }

  /** Chia sẻ đường dẫn công khai của hóa đơn cho khách (Zalo qua Web Share, hoặc sao chép đường dẫn). */
  protected shareInvoice(invoice: InvoiceDetail): void {
    if (!invoice.publicToken) return;
    const url = publicInvoiceUrl(location.origin, invoice.publicToken);
    void this.sharing.share(invoiceSharePayload(invoice, url));
  }

  /** Lần trừ cọc do hệ thống ghi khi trả phòng: không có nút xóa (backend cũng từ chối). */
  protected canDelete(payment: Payment): boolean {
    return payment.method !== 'DEPOSIT';
  }

  protected removePayment(payment: Payment): void {
    this.confirm.confirmDelete({
      title: 'Xóa lần thu này?',
      content: `${formatVnd(payment.amount)} (${this.methodLabels[payment.method]}) lúc ${formatDisplayDateTime(payment.paidAt)}. Số còn nợ của hóa đơn sẽ được tính lại.`,
      okText: 'Xóa lần thu',
      cancelText: 'Giữ lại',
      action: async () => {
        await firstValueFrom(this.paymentApi.delete(payment.id));
        this.message.success('Đã xóa lần thu');
        await this.load();
      },
    });
  }

  private async load(): Promise<void> {
    this.loading.set(true);
    this.loadFailed.set(false);
    try {
      const [invoice, payments] = await Promise.all([
        firstValueFrom(this.api.get(this.invoiceId)),
        firstValueFrom(this.paymentApi.list(this.invoiceId)),
      ]);
      this.invoice.set(invoice);
      this.payments.set(payments);
    } catch {
      // errorInterceptor đã báo lỗi; hiện nút "Thử lại" để người dùng không bị kẹt.
      this.loadFailed.set(true);
    } finally {
      this.loading.set(false);
    }
  }
}
