package com.aibook.repository;

import com.aibook.model.entity.BookOrganizationJob;
import com.aibook.model.entity.User;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookOrganizationJobRepository extends JpaRepository<BookOrganizationJob, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> lockQueueOwner(@Param("id") Long id);

    List<BookOrganizationJob> findTop20ByUserIdOrderByIdDesc(Long userId);

    Optional<BookOrganizationJob> findByIdAndUserId(Long id, Long userId);
}
