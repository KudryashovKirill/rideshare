package com.example.audit_service.controller;

import com.example.audit_service.service.AuditService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/internal")
public class AuditControllerInternal {
    private final AuditService auditService;

    public AuditControllerInternal(AuditService auditService) {
        this.auditService = auditService;
    }

    @GetMapping("/audit/rides/{rideId}")
    @PreAuthorize("hasRole('SERVICE')")
    public AuditResponse auditEvents(@PathVariable UUID rideId) {
        List<String> events = auditService.getAuditEventsForRide(rideId);
        return new AuditResponse(rideId, events);
    }

    @GetMapping("/admin/info")
    @PreAuthorize("hasRole('AUDITOR')")
    public Map<String, String> info() {
        return Map.of("service", "audit-service", "status", "ok");
    }

    public record AuditResponse(UUID rideId, List<String> events) {
    }
}
