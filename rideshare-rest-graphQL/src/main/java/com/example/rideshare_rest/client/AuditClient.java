package com.example.rideshare_rest.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.UUID;

import static org.springframework.security.oauth2.client.web.client.RequestAttributeClientRegistrationIdResolver.clientRegistrationId;
import static org.springframework.security.oauth2.client.web.client.RequestAttributePrincipalResolver.principal;

@Component
public class AuditClient {

    private static final Logger log = LoggerFactory.getLogger(AuditClient.class);
    private final RestClient auditRestClient;

    public AuditClient(RestClient auditRestClient) {
        this.auditRestClient = auditRestClient;
    }

    public Object getRideAudit(UUID rideId) {
        log.info("Calling audit-service for ride {}", rideId);
        return auditRestClient.get()
                .uri("/internal/audit/rides/{id}", rideId)
                .attributes(clientRegistrationId("audit"))
                .attributes(principal("rideshare-service"))
                .retrieve()
                .body(Object.class);
    }
}
