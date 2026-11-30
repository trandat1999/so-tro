import { isDebtCarriedOver } from './carried-over';
import { InvoiceSummary, RoomDebt } from './invoice.models';

/** Nợ nhiều nhất trước; bằng nhau thì xếp theo mã phòng (101 trước 102, 9 trước 10). */
export function sortDebts(debts: RoomDebt[]): RoomDebt[] {
  return [...debts].sort(
    (a, b) => b.debt - a.debt || a.roomCode.localeCompare(b.roomCode, 'vi', { numeric: true }),
  );
}

/** Tra nhanh công nợ theo id phòng để tô màu thẻ phòng. */
export function debtsByRoom(debts: RoomDebt[]): Map<number, RoomDebt> {
  return new Map(debts.filter((d) => d.debt > 0).map((d) => [d.roomId, d]));
}

export function totalDebt(debts: RoomDebt[]): number {
  return debts.reduce((sum, d) => sum + d.debt, 0);
}

/**
 * Hóa đơn chưa thu đủ mới nhất trong danh sách (kỳ lớn nhất, bằng nhau thì id lớn nhất), hoặc null.
 * Công nợ kỳ trước được gộp sang hóa đơn kỳ sau nên đây là nơi chủ trọ nên thu tiền; hóa đơn đã chuyển nợ
 * (carriedOver) không còn thu được nữa nên bị bỏ qua.
 */
export function pickLatestOpenInvoice(invoices: InvoiceSummary[]): InvoiceSummary | null {
  let latest: InvoiceSummary | null = null;
  for (const invoice of invoices) {
    if (invoice.outstanding <= 0 || isDebtCarriedOver(invoice)) continue;
    if (
      !latest ||
      invoice.period > latest.period ||
      (invoice.period === latest.period && invoice.id > latest.id)
    ) {
      latest = invoice;
    }
  }
  return latest;
}
