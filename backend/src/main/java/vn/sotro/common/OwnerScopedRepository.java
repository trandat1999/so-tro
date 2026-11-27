package vn.sotro.common;

import java.util.Optional;
import org.springframework.data.repository.NoRepositoryBean;
import org.springframework.data.repository.Repository;

/**
 * Repository cho entity thuộc một chủ trọ. Cố ý không kế thừa JpaRepository để không có sẵn
 * findById, findAll, deleteById (những hàm không lọc theo owner_id): mọi truy vấn phải kèm ownerId.
 */
@NoRepositoryBean
public interface OwnerScopedRepository<T extends OwnerScopedEntity> extends Repository<T, Long> {

	<S extends T> S save(S entity);

	void delete(T entity);

	Optional<T> findByIdAndOwnerId(Long id, Long ownerId);

}
