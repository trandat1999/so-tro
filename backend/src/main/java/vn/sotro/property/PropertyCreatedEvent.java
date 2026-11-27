package vn.sotro.property;

/**
 * Phát ra khi tạo cơ sở mới, trong cùng transaction. Các feature khác (ví dụ dịch vụ mặc định)
 * lắng nghe sự kiện này để property không phải phụ thuộc ngược vào chúng.
 */
public record PropertyCreatedEvent(Long ownerId, Long propertyId) {
}
