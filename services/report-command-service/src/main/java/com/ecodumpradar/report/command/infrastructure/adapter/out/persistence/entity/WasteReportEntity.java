package com.ecodumpradar.report.command.infrastructure.adapter.out.persistence.entity;

import com.ecodumpradar.report.command.domain.model.ReportSeverity;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "waste_reports")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WasteReportEntity {

    @Id
    private UUID id;

    @Column(nullable = false)
    private UUID reporterId;

    @Column(nullable = false, length = 150)
    private String reporterEmail;

    @Column(nullable = false)
    private double latitude;

    @Column(nullable = false)
    private double longitude;

    @Column(nullable = false, length = 250)
    private String addressReference;

    @Column(nullable = false, length = 1000)
    private String description;

    @Column(length = 500)
    private String imageUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReportSeverity severity;

    @Column(nullable = false, length = 40)
    private String status;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;
}