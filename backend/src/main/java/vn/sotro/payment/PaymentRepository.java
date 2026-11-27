package vn.sotro.payment;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.sotro.common.OwnerScopedRepository;

public interface PaymentRepository extends OwnerScopedRepository<Payment> {

	List<Payment> findByOwnerIdAndInvoiceIdOrderByPaidAtAscIdAsc(Long ownerId, Long invoiceId);

	/** Tổng số đã thu của hóa đơn (không tính lần đã xóa mềm). */
	@Query("select coalesce(sum(p.amount), 0) from Payment p where p.ownerId = :ownerId and p.invoiceId = :invoiceId")
	BigDecimal sumByInvoice(@Param("ownerId") Long ownerId, @Param("invoiceId") Long invoiceId);

}
