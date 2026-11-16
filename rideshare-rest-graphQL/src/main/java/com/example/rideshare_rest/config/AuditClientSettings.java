package com.example.rideshare_rest.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;

@ConfigurationProperties("app.audit")
public record AuditClientSettings(
        String baseUrl, Duration connectTimeout, Duration readTimeout,
        Duration budget, Duration reserve, int maxAttempts,
        Duration initialWait, Duration maxWait, double jitter) {

    public AuditClientSettings {
        if (baseUrl == null || connectTimeout == null || readTimeout == null || budget == null
                || reserve == null || initialWait == null || maxWait == null) {
            throw new IllegalArgumentException("Все параметры клиента аудита обязательны");
        }
        if (connectTimeout.isNegative() || connectTimeout.isZero()
                || readTimeout.isNegative() || readTimeout.isZero()
                || budget.isNegative() || budget.isZero() || reserve.isNegative()
                || initialWait.isNegative() || maxWait.compareTo(initialWait) < 0
                || maxAttempts < 1 || maxAttempts > 2 || !Double.isFinite(jitter) || jitter < 0 || jitter > 1) {
            throw new IllegalArgumentException("Некорректная политика повторов");
        }
    }

    public Duration attemptAllowance() {
        return connectTimeout.plus(readTimeout);
    }
}