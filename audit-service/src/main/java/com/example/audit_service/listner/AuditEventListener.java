package com.example.audit_service.listner;

import com.example.audit_service.config.RabbitMQConfig;
import com.example.audit_service.entity.AuditEntryEntity;
import com.example.audit_service.model.AuditEntry;
import com.example.audit_service.storage.AuditEntryJpaRepository;
import com.example.audit_service.storage.AuditStorage;
import com.example.audit_service.storage.ProcessedMessageRepository;
import com.example.rideshare.events.BookingEvent;
import com.example.rideshare.events.EventMetadata;
import com.example.rideshare.events.RideEvent;
import com.example.rideshare.events.UserEvent;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;

/**
 * Единый идемпотентный слушатель доменных событий из RabbitMQ (паттерн Transactional Inbox).
 */
@Component
public class AuditEventListener {
    private static final Logger log = LoggerFactory.getLogger(AuditEventListener.class);

    private final AuditStorage auditStorage;
    private final AuditEntryJpaRepository entries;
    private final ProcessedMessageRepository inbox;
    private final JsonMapper jsonMapper;
    private final MeterRegistry meters;

    @Autowired
    public AuditEventListener(AuditStorage auditStorage,
                              AuditEntryJpaRepository entries,
                              ProcessedMessageRepository inbox,
                              JsonMapper jsonMapper,
                              MeterRegistry meters) {
        this.auditStorage = auditStorage;
        this.entries = entries;
        this.inbox = inbox;
        this.jsonMapper = jsonMapper;
        this.meters = meters;
    }

    @Transactional
    @RabbitListener(queues = RabbitMQConfig.AUDIT_QUEUE, messageConverter = "")
    public void handleEvent(Message message) {
        meters.counter("rideshare.audit.attempts").increment();

        try {
            byte[] body = message.getBody();
            if (!"application/json".equals(message.getMessageProperties().getContentType())
                    || body == null || body.length > 65536) {
                throw new IllegalArgumentException("Ожидается JSON размером до 64 КиБ");
            }

            JsonNode root = jsonMapper.reader()
                    .without(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                    .readTree(body);

            JsonNode metaNode = root.get("eventMetadata");
            JsonNode payloadNode = root.get("payload");
            if (metaNode == null || metaNode.isNull() || payloadNode == null || !payloadNode.isObject()) {
                throw new IllegalArgumentException("Отсутствуют обязательные секции eventMetadata или payload");
            }

            EventMetadata metadata = jsonMapper.treeToValue(metaNode, EventMetadata.class);
            if (metadata == null || metadata.eventId() == null || metadata.eventId().isBlank()
                    || metadata.eventType() == null || metadata.eventType().isBlank()
                    || metadata.timestamp() == null) {
                throw new IllegalArgumentException("Неполные метаданные события");
            }

            UUID eventId = UUID.fromString(metadata.eventId());
            String subject = extractSubject(metadata.eventType(), payloadNode);
            String description = buildDescription(metadata.eventType(), payloadNode);

            String oldRequestId = MDC.get("requestId");
            if (metadata.correlationId() != null && !metadata.correlationId().isBlank()) {
                MDC.put("requestId", metadata.correlationId());
            }

            try {
                // Атомарный захват ключа в PostgreSQL Inbox: 1 = впервые, 0 = дубликат
                boolean duplicate = inbox.claim(eventId, Instant.now()) == 0;

                if (!duplicate) {
                    entries.saveAndFlush(new AuditEntryEntity(
                            eventId,
                            metadata.eventType(),
                            subject,
                            metadata.correlationId(),
                            metadata.timestamp(),
                            Instant.now(),
                            new String(body, StandardCharsets.UTF_8)
                    ));
                }

                // Метрики и in-memory лог обновляются только после успешного commit транзакции БД
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        meters.counter("rideshare.audit.events", "result", duplicate ? "duplicate" : "processed").increment();

                        if (!duplicate) {
                            AuditEntry inMemoryEntry = auditStorage.save(new AuditEntry(
                                    0,
                                    metadata.eventId(),
                                    metadata.eventType(),
                                    metadata.source(),
                                    metadata.correlationId(),
                                    metadata.timestamp(),
                                    Instant.now(),
                                    description
                            ));
                            log.atInfo()
                                    .addKeyValue("event", "audit.committed")
                                    .addKeyValue("eventId", eventId)
                                    .addKeyValue("eventType", metadata.eventType())
                                    .addKeyValue("subject", subject)
                                    .log("[AUDIT #{}] {} | {}", inMemoryEntry.sequenceNumber(), metadata.eventType(), description);
                        } else {
                            log.atWarn()
                                    .addKeyValue("event", "audit.duplicate")
                                    .addKeyValue("eventId", eventId)
                                    .addKeyValue("eventType", metadata.eventType())
                                    .log("Дубликат события пропущен: eventId={}", eventId);
                        }
                    }
                });
            } finally {
                if (oldRequestId == null) {
                    MDC.remove("requestId");
                } else {
                    MDC.put("requestId", oldRequestId);
                }
            }
        } catch (Exception e) {
            log.error("Ошибка обработки события (будет повтор или отправка в DLQ): {}", e.getMessage(), e);
            throw new RuntimeException("Не удалось обработать событие", e);
        }
    }

    private static String extractSubject(String eventType, JsonNode payloadNode) {
        JsonNode idNode = payloadNode.has("id") ? payloadNode.get("id") : payloadNode.get("rideId");
        if (idNode == null || idNode.asText().isBlank()) {
            throw new IllegalArgumentException("В payload отсутствует идентификатор сущности (id / rideId)");
        }
        String aggregate = eventType.contains(".") ? eventType.substring(0, eventType.indexOf('.')) : eventType;
        return aggregate + "/" + idNode.asText();
    }

    /**
     * Формирует человекочитаемое описание события для аудит-лога.
     */
    private String buildDescription(String eventType, JsonNode payloadNode) throws Exception {
        return switch (eventType) {
            case "ride.created" -> {
                RideEvent.Created e = jsonMapper.treeToValue(payloadNode, RideEvent.Created.class);
                yield String.format("Создана поездка из \"%s\" в \"%s\", время отправления %s, время прибытия %s. Оставшихся мест %d",
                        e.departureCity(), e.arrivalCity(), e.departureTime(), e.arrivalTime(), e.freeSeats());
            }
            case "ride.updated" -> {
                RideEvent.Updated e = jsonMapper.treeToValue(payloadNode, RideEvent.Updated.class);
                yield String.format("Обновлена поездка id=%s", e.id());
            }
            case "ride.deleted" -> {
                RideEvent.Deleted e = jsonMapper.treeToValue(payloadNode, RideEvent.Deleted.class);
                yield String.format("Удалена поездка id=%s", e.id());
            }
            case "ride.enriched" -> {
                RideEvent.Enriched e = jsonMapper.treeToValue(payloadNode, RideEvent.Enriched.class);
                yield String.format("Сформирована дополнительная информация о поездке id=%s", e.rideId());
            }
            case "user.created" -> {
                UserEvent.Created e = jsonMapper.treeToValue(payloadNode, UserEvent.Created.class);
                yield String.format("Создан пользователь «%s»", e.fullName());
            }
            case "user.updated" -> {
                UserEvent.Updated e = jsonMapper.treeToValue(payloadNode, UserEvent.Updated.class);
                yield String.format("Обновлен пользователь id=%s", e.id());
            }
            case "user.deleted" -> {
                UserEvent.Deleted e = jsonMapper.treeToValue(payloadNode, UserEvent.Deleted.class);
                yield String.format("Удалён пользователь id=%s", e.id());
            }
            case "booking.created" -> {
                BookingEvent.Created e = jsonMapper.treeToValue(payloadNode, BookingEvent.Created.class);
                yield String.format("Создано бронирование на поездку с id=%s. Забронированных мест %d",
                        e.rideId(), e.requestedSeats());
            }
            case "booking.updated" -> {
                BookingEvent.Updated e = jsonMapper.treeToValue(payloadNode, BookingEvent.Updated.class);
                yield String.format("Обновлено бронирование с id=%s", e.id());
            }
            case "booking.deleted" -> {
                BookingEvent.Deleted e = jsonMapper.treeToValue(payloadNode, BookingEvent.Deleted.class);
                yield String.format("Удалено бронирование id=%s", e.id());
            }
            default -> "Неизвестное событие: " + eventType;
        };
    }
}