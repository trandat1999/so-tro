-- Thêm hình thức "trừ cọc" để ghi tiền cọc đã trừ vào hóa đơn cuối khi trả phòng.
ALTER TABLE payment DROP CONSTRAINT ck_payment_method;
ALTER TABLE payment ADD CONSTRAINT ck_payment_method CHECK (method IN ('CASH', 'TRANSFER', 'DEPOSIT'));
