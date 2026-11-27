package vn.sotro.invoice.dto;

import java.math.BigDecimal;

/** Công nợ của một phòng: tổng số còn thiếu của các hóa đơn chưa thanh toán đủ. */
public record RoomDebtResponse(Long roomId, String roomCode, BigDecimal debt, int unpaidInvoices) {
}
