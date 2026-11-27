import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { NzAlertModule } from 'ng-zorro-antd/alert';
import { NzButtonModule } from 'ng-zorro-antd/button';
import { NzIconModule } from 'ng-zorro-antd/icon';
import { NzSpinModule } from 'ng-zorro-antd/spin';
import { NzTagModule } from 'ng-zorro-antd/tag';
import { firstValueFrom } from 'rxjs';
import { APP_PATHS } from '../../core/app-paths';
import { DisplayDatePipe } from '../../shared/date/display-date.pipe';
import { formatPeriod } from '../../shared/date/period';
import { VndPipe } from '../../shared/money/vnd.pipe';
import { InvoiceApi } from './invoice.api';
import { INVOICE_STATUS_COLORS, INVOICE_STATUS_LABELS, InvoiceDetail } from './invoice.models';
import { lineMath, lineTypeLabel } from './invoice-lines';

/** Chi tiết một hóa đơn: các khoản, tổng tiền, đã thu và còn nợ. */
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

  private readonly invoiceId = Number(this.route.snapshot.paramMap.get('id'));

  protected readonly invoicesPath = APP_PATHS.invoices;
  protected readonly statusLabels = INVOICE_STATUS_LABELS;
  protected readonly statusColors = INVOICE_STATUS_COLORS;
  protected readonly formatPeriod = formatPeriod;
  protected readonly lineTypeLabel = lineTypeLabel;
  protected readonly lineMath = lineMath;

  protected readonly invoice = signal<InvoiceDetail | null>(null);
  protected readonly loading = signal(true);
  protected readonly loadFailed = signal(false);

  ngOnInit(): void {
    void this.load();
  }

  protected reload(): void {
    void this.load();
  }

  private async load(): Promise<void> {
    this.loading.set(true);
    this.loadFailed.set(false);
    try {
      this.invoice.set(await firstValueFrom(this.api.get(this.invoiceId)));
    } catch {
      // errorInterceptor đã báo lỗi; hiện nút "Thử lại" để người dùng không bị kẹt.
      this.loadFailed.set(true);
    } finally {
      this.loading.set(false);
    }
  }
}
