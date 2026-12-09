package com.example.audit_service.storage;

import com.example.audit_service.entity.AuditEntryEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface AuditEntryJpaRepository extends JpaRepository<AuditEntryEntity, UUID> {
}