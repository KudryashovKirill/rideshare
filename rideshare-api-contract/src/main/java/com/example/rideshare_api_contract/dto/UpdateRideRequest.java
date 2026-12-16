package com.example.rideshare_api_contract.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

@Schema(description = "Полное обновление поездки(PUT). Все обязательные поля должны присутствовать." +
        " Водитель не меняется")
public record UpdateRideRequest(
        @Schema(description = "Место отправления", example = "Москва", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "Место отправления не может быть пустым или null")
        String departureCity,

        @Schema(description = "Место прибытия", example = "Санкт-Петербург", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "Место прибытия не может быть пустым или null")
        String arrivalCity,

        @Schema(description = "Время отправления", example = "2026-03-16T18:07:08",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "Время отправления не может быть null")
        LocalDateTime departureTime,

        @Schema(description = "Время прибытия", example = "2026-03-17T02:07:08",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "Время прибытия не может быть null")
        LocalDateTime arrivalTime,

        @Schema(description = "Количество мест в автомобиле", example = "4",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "Количество мест не может быть null")
        Integer totalSeats,

        @Schema(description = "Свободное количество мест на момент просмотра объявления", example = "2",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "Количество свободных мест не может быть null")
        Integer freeSeats,

        @Schema(description = "Статус поездки", example = "FULL",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        RideStatus status,

        @Schema(description = "Цена поездки", example = "1000", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "цена не может быть null")
        Integer price
) {
}
