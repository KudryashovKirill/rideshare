package com.example.rideshare_api_contract.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

/**
 * Запрос для частичного обновления поездки (PATCH, семантика JSON Merge Patch).
 * <p>
 * Все поля необязательны. Передайте только то, что нужно изменить.
 * Поля, которые не переданы (null), сервис оставляет без изменений.
 */
@Schema(description = "Частичное обновление поездки. Передайте только те поля, которые нужно изменить.")
public record PatchRideRequest(
        @Schema(description = "Место отправления", example = "Москва")
        String departureCity,

        @Schema(description = "Место прибытия", example = "Санкт-Петербург")
        String arrivalCity,

        @Schema(description = "Время отправления", example = "2026-03-16T18:07:08")
        LocalDateTime departureTime,

        @Schema(description = "Время прибытия", example = "2026-03-17T02:07:08")
        LocalDateTime arrivalTime,

        @Schema(description = "Количество мест в автомобиле", example = "4")
        Integer totalSeats,

        @Schema(description = "Свободное количество мест на момент просмотра объявления", example = "2")
        Integer freeSeats,

        @Schema(description = "Статус поездки", example = "FULL")
        RideStatus status,

        @Schema(description = "Цена поездки", example = "1000")
        Integer price
) {
}
