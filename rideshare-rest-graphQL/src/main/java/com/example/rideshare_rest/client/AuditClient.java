package com.example.rideshare_rest.client;

import com.example.rideshare_api_contract.dto.RideAuditResponse;
import com.example.rideshare_rest.service.AuditProtection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

import static org.springframework.security.oauth2.client.web.client.RequestAttributeClientRegistrationIdResolver.clientRegistrationId;
import static org.springframework.security.oauth2.client.web.client.RequestAttributePrincipalResolver.principal;

@Component
public class AuditClient {
    private static final Logger log = LoggerFactory.getLogger(AuditClient.class);

    private final RestClient auditRestClient;
    private final AuditProtection auditProtection;

    public AuditClient(RestClient auditRestClient, AuditProtection auditProtection) {
        this.auditRestClient = auditRestClient;
        this.auditProtection = auditProtection;
    }

    public RideAuditResponse getRideAudit(UUID rideId) {
        log.info("Calling audit-service for ride {}", rideId);
        return auditProtection.execute(rideId, () -> {
            UpstreamAuditPayload raw = auditRestClient.get()
                    .uri("/internal/audit/rides/{id}", rideId)
                    .attributes(clientRegistrationId("audit"))
                    .attributes(principal("rideshare-service"))
                    .retrieve()
                    .body(UpstreamAuditPayload.class);
            if (raw == null) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Пустой ответ сервиса аудита");
            }
            return new RideAuditResponse(raw.rideId(), raw.events());
        });
    }

    private record UpstreamAuditPayload(UUID rideId, List<String> events) {}
}