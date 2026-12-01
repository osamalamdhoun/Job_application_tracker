package com.jobtracker.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "reminders")
@Getter @Setter @NoArgsConstructor
public class Reminder {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "application_id", nullable = false) private JobApplication application;
@ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "user_id", nullable = false) private User user;
@Column(nullable = false) private Instant dueAt;
@Column(nullable = false, columnDefinition = "text") private String message;
@Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private ReminderType type;
@Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private ReminderStatus status;
private Instant sentAt;
}
