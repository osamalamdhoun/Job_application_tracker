package com.jobtracker.repository;

import com.jobtracker.domain.*;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReminderRepository extends JpaRepository<Reminder, UUID> {
    Optional<Reminder> findByIdAndApplicationIdAndUserId(UUID id, UUID applicationId, UUID userId);
    List<Reminder> findByUserId(UUID userId);
    List<Reminder> findByApplicationIdAndUserId(UUID applicationId, UUID userId);
    List<Reminder> findByApplicationIdAndTypeAndStatus(UUID applicationId, ReminderType type, ReminderStatus status);
    List<Reminder> findByStatusAndDueAtLessThanEqualOrderByDueAtAsc(ReminderStatus status, Instant dueAt);
    List<Reminder> findByUserIdAndStatus(UUID userId, ReminderStatus status);
}
