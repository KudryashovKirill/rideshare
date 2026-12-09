package com.example.rideshare_rest.event;

import com.example.rideshare.events.EventEnvelope;
import com.example.rideshare.events.RideEvent;
import com.example.rideshare.events.RoutingKeys;
import com.example.rideshare_api_contract.dto.RideResponse;
import com.example.rideshare_rest.entity.OutboxEventEntity;
import com.example.rideshare_rest.storage.OutboxEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;

@Component
public class RideEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(RideEventPublisher.class);
    private static final String SOURCE = "rideshare-backend";

    private final OutboxEventRepository outbox;
    private final JsonMapper jsonMapper;

    public RideEventPublisher(OutboxEventRepository outbox, JsonMapper jsonMapper) {
        this.outbox = outbox;
        this.jsonMapper = jsonMapper;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void publishCreated(RideResponse ride) {
        var event = new RideEvent.Created(
                ride.getId(),
                ride.getDriver().getId(),
                ride.getDepartureCity(),
                ride.getArrivalCity(),
                ride.getDepartureTime(),
                ride.getArrivalTime(),
                ride.getTotalSeats(),
                ride.getFreeSeats(),
                ride.getStatus().toString(),
                ride.getPrice()
        );
        enqueue(RoutingKeys.RIDE_CREATED, event);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void publishUpdated(RideResponse ride) {
        var event = new RideEvent.Updated(
                ride.getId(),
                ride.getDepartureCity(),
                ride.getArrivalCity(),
                ride.getDepartureTime(),
                ride.getArrivalTime(),
                ride.getTotalSeats(),
                ride.getFreeSeats(),
                ride.getStatus().toString(),
                ride.getPrice()
        );
        enqueue(RoutingKeys.RIDE_UPDATED, event);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void publishDeleted(RideResponse ride) {
        var event = new RideEvent.Deleted(
                ride.getId(),
                ride.getDriver().getId(),
                ride.getDepartureCity(),
                ride.getArrivalCity(),
                ride.getDepartureTime(),
                ride.getArrivalTime()
        );
        enqueue(RoutingKeys.RIDE_DELETED, event);
    }

    private void enqueue(String routingKey, RideEvent event) {
        String requestId = MDC.get("requestId");
        String correlationId = (requestId != null && !requestId.isBlank()) ? requestId : UUID.randomUUID().toString();
        EventEnvelope<RideEvent> envelope = EventEnvelope.wrap(event, SOURCE, routingKey, correlationId);
        UUID eventId = UUID.fromString(envelope.eventMetadata().eventId());

        outbox.save(new OutboxEventEntity(
                eventId,
                routingKey,
                routingKey,
                jsonMapper.writeValueAsString(envelope),
                envelope.eventMetadata().timestamp()
        ));
        log.info("Событие записано в Outbox: {} [eventId={}]", routingKey, eventId);
    }
}