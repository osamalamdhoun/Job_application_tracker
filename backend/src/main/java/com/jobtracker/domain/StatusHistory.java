package com.jobtracker.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "status_history")
@Getter @Setter @NoArgsConstructor
public class StatusHistory {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "application_id", nullable = false) private JobApplication application;
@Enumerated(EnumType.STRING) @Column(length = 20) private ApplicationStatus fromStatus;
@Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private ApplicationStatus toStatus;
@Column(nullable = false) private Instant changedAt = Instant.now();
}
