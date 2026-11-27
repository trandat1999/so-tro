package vn.sotro.property;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import vn.sotro.common.OwnerScopedRepository;

public interface PropertyRepository extends OwnerScopedRepository<Property> {

	Page<Property> findByOwnerIdOrderByNameAscIdAsc(Long ownerId, Pageable pageable);

}
