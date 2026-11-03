package com.example.audit_service.controller;

import com.example.audit_service.model.AuditEntry;
import com.example.audit_service.service.AuditService;
import com.example.audit_service.service.DiagnosticMode;
import com.example.audit_service.storage.AuditStorage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/audit")
public class AuditController {

    private static final Logger log = LoggerFactory.getLogger(AuditController.class);

    private final AuditStorage auditStorage;
    private final AuditService auditService;
    private final DiagnosticMode diagnosticMode;

    public AuditController(AuditStorage auditStorage,
                           AuditService auditService,
                           DiagnosticMode diagnosticMode) {
        this.auditStorage = auditStorage;
        this.auditService = auditService;
        this.diagnosticMode = diagnosticMode;
    }

    /**
     * Возвращает последние аудит-записи.
     * Пример: GET /api/audit?limit=50
     */
    @GetMapping
    public Map<String, Object> getAuditLog(@RequestParam(defaultValue = "100") int limit) {
        List<AuditEntry> entries = auditStorage.findLatest(limit);
        return Map.of(
                "totalEntries", auditStorage.count(),
                "showing", entries.size(),
                "entries", entries
        );
    }

    @GetMapping("/{correlationId}")
    public Map<String, Object> getByCorrelationId(@PathVariable String correlationId) {
        List<AuditEntry> entries = auditStorage.findByCorrelationId(correlationId)
                .stream()
                .sorted((a, b) -> Long.compare(a.sequenceNumber(), b.sequenceNumber()))
                .toList();

        return Map.of(
                "totalEntries", auditStorage.count(),
                "showing", entries.size(),
                "entries", entries
        );
    }

    /**
     * Целевой эндпоинт аудита поездки.
     * Проходит через AuditService: замеряет таймеры, пишет в ECS-лог и поддерживает сбои (SLOW/FAIL).
     */
    @GetMapping("/rides/{id}")
    public Map<String, Object> getRideAuditRecord(@PathVariable UUID id) {
        log.info("Serving audit record for ride {}", id);

        List<String> events = auditService.getAuditEventsForRide(id);

        return Map.of(
                "rideId", id,
                "status", "VERIFIED",
                "auditedBy", "rideshare-audit-service",
                "events", events
        );
    }

    /**
     * Эндпоинт установки диагностического режима для скрипта set-diagnostic-mode.ps1.
     * Пример: POST /api/audit/diagnostic/mode?mode=FAIL&seconds=60
     */
    @PostMapping("/diagnostic/mode")
    public DiagnosticMode.Setting setDiagnosticMode(
            @RequestParam DiagnosticMode.Mode mode,
            @RequestParam(defaultValue = "60") int seconds) {
        log.warn("Diagnostic mode changed to {} for {} seconds", mode, seconds);
        return diagnosticMode.change(mode, seconds);
    }

    /**
     * Эндпоинт чтения текущего режима диагностики.
     * Пример: GET /api/audit/diagnostic/mode
     */
    @GetMapping("/diagnostic/mode")
    public DiagnosticMode.Setting getDiagnosticMode() {
        return diagnosticMode.current();
    }
}