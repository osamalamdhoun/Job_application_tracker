package com.jobtracker.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "job_applications")
@Getter @Setter @NoArgsConstructor
public class JobApplication {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "user_id", nullable = false) private User user;
@ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "company_id", nullable = false) private Company company;
@Column(nullable = false) private String title;
@Column(length = 2048) private String jobUrl;
private String location;
@Column(precision = 19, scale = 2) private BigDecimal salaryMin;
@Column(precision = 19, scale = 2) private BigDecimal salaryMax;
@Column(length = 3) private String currency;
@Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private ApplicationStatus status;
@Column(nullable = false) private int position;
private Instant appliedAt;
@Column(columnDefinition = "text") private String notes;
@Column(nullable = false, updatable = false) private Instant createdAt = Instant.now();
@Column(nullable = false) private Instant updatedAt = Instant.now();
@Version @Column(nullable = false) private long version;

}
