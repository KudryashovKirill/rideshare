package com.example.rideshare_rest.client;

import com.example.rideshare_rest.service.AuditRetry;
import com.example.rideshare_rest.service.HttpFailures;
import com.example.rideshare_rest.service.TimeBudget;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.core.OAuth2AuthorizationException;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

import static org.springframework.security.oauth2.client.web.client.RequestAttributeClientRegistrationIdResolver.clientRegistrationId;
import static org.springframework.security.oauth2.client.web.client.RequestAttributePrincipalResolver.principal;

@Component
public class AuditClient {
        private static final Logger log = LoggerFactory.getLogger(AuditClient.class);

        private final RestClient auditRestClient;
        private final AuditRetry auditRetry;

        public AuditClient(RestClient auditRestClient, AuditRetry auditRetry) {
            this.auditRestClient = auditRestClient;
            this.auditRetry = auditRetry;
        }

    public Object getRideAudit(UUID rideId) {
        log.info("Calling audit-service for ride {}", rideId);
        try {
            return auditRetry.execute(() -> {
                Object response = auditRestClient.get()
                        .uri("/internal/audit/rides/{id}", rideId)
                        .attributes(clientRegistrationId("audit"))
                        .attributes(principal("rideshare-service"))
                        .retrieve()
                        .body(Object.class);
                if (response == null) {
                    throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Пустой ответ сервиса аудита");
                }
                return response;
            });
        } catch (TimeBudget.Exhausted exhausted) {
            throw new ResponseStatusException(HttpStatus.GATEWAY_TIMEOUT, exhausted.getMessage(), exhausted);
        } catch (RestClientException | OAuth2AuthorizationException failure) {
            String result = HttpFailures.result(failure);
            log.atWarn()
                    .addKeyValue("event", "audit.unavailable")
                    .addKeyValue("outcome", result)
                    .log("Сервис аудита недоступен");
            HttpStatus status = "timeout".equals(result) ? HttpStatus.GATEWAY_TIMEOUT : HttpStatus.BAD_GATEWAY;
            throw new ResponseStatusException(status, "Сервис аудита недоступен; причина: " + result, failure);
        }
    }
}
