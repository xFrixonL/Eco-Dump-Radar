package com.ecodumpradar.report.command.infrastructure.adapter.out.persistence.repository;

import com.ecodumpradar.report.command.infrastructure.adapter.out.persistence.entity.OutboxEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface JpaOutboxEventRepository extends JpaRepository<OutboxEventEntity, UUID> {
    List<OutboxEventEntity> findTop20ByPublishedFalseOrderByCreatedAtAsc();
}