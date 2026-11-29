package dev.wiame.sentinel_api.repository;

import dev.wiame.sentinel_api.entity.AuditLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditLogRepository extends JpaRepository<AuditLogEntity, Long> {
}