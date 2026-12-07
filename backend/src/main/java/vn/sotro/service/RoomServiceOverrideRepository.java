package vn.sotro.service;

import java.util.Collection;
import java.util.List;
import vn.sotro.common.OwnerScopedRepository;

public interface RoomServiceOverrideRepository extends OwnerScopedRepository<RoomServiceOverride> {

	List<RoomServiceOverride> findByOwnerIdAndRoomId(Long ownerId, Long roomId);

	List<RoomServiceOverride> findByOwnerIdAndRoomIdIn(Long ownerId, Collection<Long> roomIds);

}
