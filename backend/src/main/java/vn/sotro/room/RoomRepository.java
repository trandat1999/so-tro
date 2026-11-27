package vn.sotro.room;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import vn.sotro.common.OwnerScopedRepository;

public interface RoomRepository extends OwnerScopedRepository<Room> {

	Optional<Room> findByIdAndOwnerIdAndPropertyId(Long id, Long ownerId, Long propertyId);

	Page<Room> findByOwnerIdAndPropertyIdOrderByFloorAscCodeAsc(Long ownerId, Long propertyId, Pageable pageable);

	Page<Room> findByOwnerIdAndPropertyIdAndStatusOrderByFloorAscCodeAsc(Long ownerId, Long propertyId,
			RoomStatus status, Pageable pageable);

	boolean existsByPropertyIdAndCode(Long propertyId, String code);

	boolean existsByPropertyIdAndCodeAndIdNot(Long propertyId, String code, Long id);

	boolean existsByOwnerIdAndPropertyId(Long ownerId, Long propertyId);

	List<Room> findByOwnerIdAndIdIn(Long ownerId, Collection<Long> ids);

	List<Room> findAllByOwnerIdAndPropertyIdOrderByFloorAscCodeAsc(Long ownerId, Long propertyId);

}
