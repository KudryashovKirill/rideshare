package com.example.rideshare_api_contract.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.UUID;

@Schema(description = "Результат запроса аудита поездки с поддержкой контролируемой деградации")
public record RideAuditResponse(
        @Schema(description = "Идентификатор поездки", example = "a6e1edbb-91dd-4764-b7f3-60749b639794")
        UUID rideId,

        @Schema(description = "Список событий аудита (пустой при деградации)")
        List<String> events,

        @Schema(description = "Признак частичного ответа из-за сбоя или ограничения сервиса аудита", example = "false")
        boolean degraded,

        @Schema(description = "Код причины деградации (null в штатном режиме)", example = "CIRCUIT_OPEN")
        String reason
) {
    public RideAuditResponse(UUID rideId, List<String> events) {
        this(rideId, events != null ? List.copyOf(events) : List.of(), false, null);
    }

    public static RideAuditResponse degraded(UUID rideId, String reason) {
        return new RideAuditResponse(rideId, List.of(), true, reason);
    }
}
