package kg.alatoo.hub.user;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

    Optional<AppUser> findByEmail(String email);

    List<AppUser> findAllByOrderByIdAsc();

    @Query("SELECT u.id FROM AppUser u WHERE u.email = :email")
    Optional<Long> findIdByEmail(String email);

    @Transactional
    @Modifying
    @Query(value = """
            INSERT INTO app_user (email, full_name, role, created_at)
            VALUES (:email, :fullName, :role, :createdAt)
            ON CONFLICT (email) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(
            @Param("email") String email,
            @Param("fullName") String fullName,
            @Param("role") String role,
            @Param("createdAt") Instant createdAt
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM AppUser u WHERE u.id = :id")
    Optional<AppUser> findLockedById(long id);
}
