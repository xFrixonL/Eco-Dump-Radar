package com.ecodumpradar.report.command.infrastructure.adapter.out.persistence.repository;

import com.ecodumpradar.report.command.infrastructure.adapter.out.persistence.entity.WasteReportEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface JpaWasteReportRepository extends JpaRepository<WasteReportEntity, UUID> {
}