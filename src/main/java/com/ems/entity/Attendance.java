package com.ems.entity;

import jakarta.persistence.*;
import lombok.*;
import java.util.UUID;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "attendance")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Attendance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Getter
    @Setter(AccessLevel.NONE)
    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    private UUID publicId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;

    @Column(nullable = false)
    private LocalDate attendanceDate;

    private LocalDateTime checkInTime;

    private LocalDateTime checkOutTime;

    private Duration workingHours;

    @Column(nullable = false)
    private boolean late;

    @Column(nullable = false)
    private boolean overtime;

    /** Prevents concurrent check-out operations from overwriting one another. */
    @Version
    @Column(nullable = false)
    private long version;

    @PrePersist
    protected void assignPublicId() {
        if (publicId == null) {
            publicId = UUID.randomUUID();
        }
    }
}