package vn.sotro.service;

import java.util.Collection;
import java.util.List;
import vn.sotro.common.OwnerScopedRepository;

public interface ServiceItemRepository extends OwnerScopedRepository<ServiceItem> {

	List<ServiceItem> findByOwnerIdAndIdIn(Long ownerId, Collection<Long> ids);

	List<ServiceItem> findByOwnerIdAndPropertyIdOrderByIdAsc(Long ownerId, Long propertyId);

	boolean existsByPropertyIdAndName(Long propertyId, String name);

	boolean existsByPropertyIdAndNameAndIdNot(Long propertyId, String name, Long id);

	boolean existsByPropertyIdAndType(Long propertyId, ServiceType type);

}
