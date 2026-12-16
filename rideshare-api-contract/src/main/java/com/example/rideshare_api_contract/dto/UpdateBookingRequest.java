package com.example.rideshare_api_contract.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Полное обновление бронирования (PUT). Все обязательные поля должны присутствовать. "
        + "Поездка и пользователь не меняются.")
public record UpdateBookingRequest(
        @Schema(description = "Статус поездки", example = "CONFIRMED", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "Статус поездки не может быть null")
        BookingStatus status,

        @Schema(description = "Количество бронируемых мест", example = "2", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "Количество бронируемых мест не может быть null")
        Integer requestedSeats
) {}
