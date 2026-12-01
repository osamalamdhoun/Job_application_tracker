package com.jobtracker.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "users")
@Getter @Setter @NoArgsConstructor
public class User {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(nullable = false, unique = true) private String email;
@Column(nullable = false) private String passwordHash;
@Column(nullable = false) private String displayName;
@Column(nullable = false) private int followUpDays = 7;
@Column(nullable = false, updatable = false) private Instant createdAt = Instant.now();
}
