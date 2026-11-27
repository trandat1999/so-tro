package vn.sotro.tenant;

import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.sotro.common.OwnerScopedRepository;

public interface TenantRepository extends OwnerScopedRepository<Tenant> {

	/** Tìm theo họ tên hoặc số điện thoại. {@code pattern} đã được chuyển thành chữ thường và bọc %. */
	@Query("""
			select t from Tenant t
			where t.ownerId = :ownerId
			  and (lower(t.fullName) like :pattern or coalesce(t.phone, '') like :pattern)
			order by t.fullName asc, t.id asc
			""")
	Page<Tenant> search(@Param("ownerId") Long ownerId, @Param("pattern") String pattern, Pageable pageable);

	List<Tenant> findByOwnerIdAndIdIn(Long ownerId, Collection<Long> ids);

}
