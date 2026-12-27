package com.aibook.repository;

import com.aibook.model.entity.ReaderBookPreference;
import com.aibook.model.entity.User;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReaderBookPreferenceRepository extends JpaRepository<ReaderBookPreference, Long> {

    Optional<ReaderBookPreference> findByUserAndBookKey(User user, String bookKey);
}
