-- Ngày dự kiến hết hạn hợp đồng (chủ trọ nhập, dùng để nhắc hợp đồng sắp hết hạn).
-- Khác end_date: end_date là ngày trả phòng thực tế do thao tác kết thúc hợp đồng đặt, và dùng để tính tiền.
ALTER TABLE contract ADD COLUMN planned_end_date DATE;

ALTER TABLE contract ADD CONSTRAINT ck_contract_planned_end
    CHECK (planned_end_date IS NULL OR planned_end_date >= start_date);

CREATE INDEX idx_contract_planned_end ON contract (owner_id, planned_end_date)
    WHERE status = 'ACTIVE' AND deleted_at IS NULL AND planned_end_date IS NOT NULL;