import { DOCUMENT } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  OnDestroy,
  OnInit,
  computed,
  inject,
  signal,
} from '@angular/core';
import { Meta, Title } from '@angular/platform-browser';
import { ActivatedRoute } from '@angular/router';
import { NzButtonModule } from 'ng-zorro-antd/button';
import { NzIconModule } from 'ng-zorro-antd/icon';
import { NzTagModule } from 'ng-zorro-antd/tag';
import { firstValueFrom } from 'rxjs';
import { LegalLinksComponent } from '../legal/legal-links.component';
import { DisplayDatePipe } from '../../shared/date/display-date.pipe';
import { formatDisplayDateTime } from '../../shared/date/dates';
import { formatPeriod } from '../../shared/date/period';
import { VndPipe } from '../../shared/money/vnd.pipe';
import { invoiceSharePayload } from '../../shared/share/invoice-share';
import { ShareService } from '../../shared/share/share.service';
import { INVOICE_STATUS_COLORS, INVOICE_STATUS_LABELS } from '../invoices/invoice.models';
import { lineMath, lineTypeLabel } from '../invoices/invoice-lines';
import { isDebtCarriedOver } from '../invoices/carried-over';
import { PAYMENT_METHOD_LABELS } from '../payments/payment.models';
import { PublicInvoiceApi } from './public-invoice.api';
import { PublicInvoice, PublicInvoiceLine } from './public-invoice.models';

type LoadState = 'loading' | 'ready' | 'notFound' | 'rateLimited' | 'error';

/** Chỉ hiện ảnh QR từ địa chỉ https để tránh nhúng nội dung lạ vào trang khách thuê. */
export function safeQrUrl(url: string | null | undefined): string | null {
  return typeof url === 'string' && url.startsWith('https://') ? url : null;
}

/**
 * Trang hóa đơn công khai cho khách thuê (/xem-hoa-don/:token): không cần đăng nhập, không có menu chủ trọ.
 * Rất gọn và chữ to vì khách thường mở từ Zalo trên điện thoại.
 */
@Component({
  selector: 'app-public-invoice-page',
  imports: [NzButtonModule, NzIconModule, NzTagModule, DisplayDatePipe, VndPipe, LegalLinksComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './public-invoice.page.html',
  styleUrl: './public-invoice.page.scss',
})
export class PublicInvoicePage implements OnInit, OnDestroy {
  private readonly route = inject(ActivatedRoute);
  private readonly api = inject(PublicInvoiceApi);
  private readonly sharing = inject(ShareService);
  private readonly document = inject(DOCUMENT);
  private readonly title = inject(Title);
  private readonly meta = inject(Meta);

  private readonly token = this.route.snapshot.paramMap.get('token') ?? '';

  protected readonly statusLabels = INVOICE_STATUS_LABELS;
  protected readonly statusColors = INVOICE_STATUS_COLORS;
  protected readonly methodLabels = PAYMENT_METHOD_LABELS;
  protected readonly formatPeriod = formatPeriod;
  protected readonly formatDateTime = formatDisplayDateTime;

  protected readonly state = signal<LoadState>('loading');
  protected readonly invoice = signal<PublicInvoice | null>(null);
  protected readonly qrFailed = signal(false);

  protected readonly qrUrl = computed(() => safeQrUrl(this.invoice()?.qrImageUrl));
  /** Còn phải trả và chưa chuyển nợ: lúc này mới cần hướng dẫn chuyển khoản. */
  protected readonly needsPayment = computed(() => {
    const invoice = this.invoice();
    return !!invoice && !this.carried() && invoice.outstandingAmount > 0;
  });
  /** Đã chuyển nợ sang kỳ sau và còn nợ: không cần chuyển khoản cho hóa đơn này nữa. */
  protected readonly carried = computed(() => {
    const invoice = this.invoice();
    return (
      !!invoice &&
      isDebtCarriedOver({
        carriedOver: invoice.carriedOver,
        outstanding: invoice.outstandingAmount,
      })
    );
  });

  ngOnInit(): void {
    this.meta.updateTag({ name: 'robots', content: 'noindex, nofollow' });
    void this.load();
  }

  ngOnDestroy(): void {
    this.meta.removeTag('name="robots"');
  }

  protected reload(): void {
    void this.load();
  }

  protected lineLabel(line: PublicInvoiceLine): string {
    return lineTypeLabel({ ...line, unit: null });
  }

  /** Dòng của hóa đơn công khai chưa có đơn vị tính nên điền null cho đúng kiểu InvoiceLine. */
  protected lineDetail(line: PublicInvoiceLine): string {
    return lineMath({ ...line, unit: null });
  }

  protected shareInvoice(invoice: PublicInvoice): void {
    const info = { ...invoice, outstanding: invoice.outstandingAmount };
    void this.sharing.share(invoiceSharePayload(info, this.document.location.href));
  }

  protected copyLink(): void {
    void this.sharing.copy(this.document.location.href, 'Đã sao chép đường dẫn hóa đơn');
  }

  protected copyAccount(account: string): void {
    void this.sharing.copy(account, 'Đã sao chép số tài khoản');
  }

  protected copyContent(content: string): void {
    void this.sharing.copy(content, 'Đã sao chép nội dung chuyển khoản');
  }

  protected onQrError(): void {
    this.qrFailed.set(true);
  }

  private async load(): Promise<void> {
    this.state.set('loading');
    this.qrFailed.set(false);
    try {
      const invoice = await firstValueFrom(this.api.get(this.token));
      this.invoice.set(invoice);
      this.title.setTitle(`Hóa đơn phòng ${invoice.roomCode} - ${formatPeriod(invoice.period)}`);
      this.state.set('ready');
    } catch (error) {
      this.invoice.set(null);
      this.state.set(stateForError(error));
    }
  }
}

function stateForError(error: unknown): LoadState {
  if (error instanceof HttpErrorResponse) {
    if (error.status === 404) return 'notFound';
    if (error.status === 429) return 'rateLimited';
  }
  return 'error';
}
