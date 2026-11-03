package com.example.audit_service.service;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class AuditService {

    private static final Logger log = LoggerFactory.getLogger(AuditService.class);

    private final DiagnosticMode diagnosticMode;
    private final MeterRegistry registry;
    private final AtomicInteger activeRequests = new AtomicInteger(0);

    public AuditService(DiagnosticMode diagnosticMode, MeterRegistry registry) {
        this.diagnosticMode = diagnosticMode;
        this.registry = registry;

        Gauge.builder("audit.active", activeRequests, AtomicInteger::get)
                .description("Количество активных запросов аудита в обработке")
                .register(registry);

        Timer.builder("audit.processing")
                .tag("result", "success")
                .serviceLevelObjectives(Duration.ofMillis(500), Duration.ofSeconds(1))
                .publishPercentileHistogram()
                .register(registry);

        Timer.builder("audit.processing")
                .tag("result", "failure")
                .serviceLevelObjectives(Duration.ofMillis(500), Duration.ofSeconds(1))
                .publishPercentileHistogram()
                .register(registry);
    }

    public List<String> getAuditEventsForRide(UUID rideId) {
        activeRequests.incrementAndGet();
        Timer.Sample sample = Timer.start(registry);
        String outcome = "failure";

        try {
            diagnosticMode.beforeCall();

            List<String> events = List.of(
                    "RIDE_CREATED",
                    "DRIVER_ASSIGNED",
                    "PAYMENT_CONFIRMED"
            );

            outcome = "success";

            log.atInfo()
                    .addKeyValue("event", "audit.fetched")
                    .addKeyValue("outcome", "success")
                    .addKeyValue("rideId", rideId.toString())
                    .log("События аудита поездки успешно получены");

            return events;

        } catch (Exception ex) {
            log.atWarn()
                    .addKeyValue("event", "audit.failed")
                    .addKeyValue("outcome", "failure")
                    .addKeyValue("failureType", ex.getClass().getSimpleName())
                    .addKeyValue("rideId", rideId.toString())
                    .log("Сбой при получении аудита поездки: {}", ex.getMessage());

            throw ex;

        } finally {
            sample.stop(Timer.builder("audit.processing")
                    .tag("result", outcome)
                    .publishPercentileHistogram()
                    .register(registry));

            registry.counter("audit.requests", "result", outcome).increment();
            activeRequests.decrementAndGet();
        }
    }
}
