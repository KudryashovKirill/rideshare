package com.example.rideshare_api_contract.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.UUID;

/**
 * DTO для создания или полного обновления бронирования (POST / PUT).
 * Все обязательные поля должны присутствовать.
 */
@Schema(description = "Запрос на создание либо полное обновление бронирования поездки")
public record BookingRequest(
        @Schema(description = "Уникальный идентификатор поездки, на которую претендует пользователь", example = "1",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "Уникальный идентификатор поездки не может быть null")
        UUID rideId,

        @Schema(description = "Уникальный идентификатор пользователя, который претендует на поездку", example = "1",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "Уникальный идентификатор пользователя не может быть null")
        UUID passengerId,

        @Schema(description = "Статус поездки", example = "CONFIRMED", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "Статус поездки не может быть null")
        BookingStatus status,

        @Schema(description = "Количество бронируемых мест", example = "2", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "Количество бронируемых мест не может быть null")
        @Positive(message = "Количество забронированных мест не может быть отрицательным")
        Integer requestedSeats
) {
}
