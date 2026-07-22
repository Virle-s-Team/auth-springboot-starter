package cool.auv.authspringbootstarter.repository;

import cool.auv.authspringbootstarter.entity.SysUser;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Temporary persistence escape hatch for already assembled {@link SysUser} entities.
 *
 * <p>Basic CRUD and queries belong to Relatic. Revisit this repository after
 * Relatic's entity-save and relationship semantics have been evaluated.</p>
 */
public interface SysUserRepository extends JpaRepository<SysUser, Long> {
}
