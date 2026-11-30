package com.aibook.repository;

import com.aibook.model.entity.BookOrganizationItem;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookOrganizationItemRepository extends JpaRepository<BookOrganizationItem, Long> {
    List<BookOrganizationItem> findByJobIdOrderByIdAsc(Long jobId);

    long countByJobUserIdAndStatusIn(Long userId, List<BookOrganizationItem.Status> statuses);

    @Query(value = """
            SELECT * FROM book_organization_items
            WHERE status IN ('PENDING', 'RUNNING') AND ready_at <= :now
            ORDER BY ready_at, id LIMIT 1
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    Optional<BookOrganizationItem> claimable(@Param("now") Instant now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from BookOrganizationItem i where i.job.id = :job and i.status = :status")
    List<BookOrganizationItem> lockByJobAndStatus(
            @Param("job") Long job, @Param("status") BookOrganizationItem.Status status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from BookOrganizationItem i where i.id = :id")
    Optional<BookOrganizationItem> lockById(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from BookOrganizationItem i where i.id = :id and i.job.id = :job and i.job.user.id = :owner")
    Optional<BookOrganizationItem> lockOwned(@Param("id") Long id, @Param("job") Long job, @Param("owner") Long owner);
}
