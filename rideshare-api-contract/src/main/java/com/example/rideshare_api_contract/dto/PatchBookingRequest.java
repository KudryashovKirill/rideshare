package com.example.rideshare_api_contract.dto;

import io.swagger.v3.oas.annotations.media.Schema;
/**
 * Запрос для частичного обновления бронирования (PATCH, семантика JSON Merge Patch).
 *
 * Все поля необязательны. Передайте только то, что нужно изменить.
 * Поля, которые не переданы (null), сервис оставляет без изменений.
 */
@Schema(description = "Частичное обновление бронирования. Передайте только те поля, которые нужно изменить.")
public record PatchBookingRequest(
        @Schema(description = "Статус поездки", example = "CONFIRMED")
        BookingStatus status,

        @Schema(description = "Количество бронируемых мест", example = "2")
        Integer requestedSeats
) {}
