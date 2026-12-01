package com.jobtracker.repository;

import com.jobtracker.domain.*;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CompanyRepository extends JpaRepository<Company, UUID> {
    Optional<Company> findByUserIdAndNameIgnoreCase(UUID userId, String name);
    List<Company> findByUserIdOrderByNameAsc(UUID userId);
}
