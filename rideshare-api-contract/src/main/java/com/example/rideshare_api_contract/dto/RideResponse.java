package com.example.rideshare_api_contract.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.server.core.Relation;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Данные поездки в ответе API.
 *
 * Расширяет RepresentationModel для поддержки HATEOAS-ссылок — поэтому здесь
 * обычный класс с Lombok, а не record.
 * Поля со значением null не попадают в JSON ответа.
 */
@Schema(description = "Информация о поездке")
@Getter
@Builder
@EqualsAndHashCode(callSuper = false)
@JsonInclude(JsonInclude.Include.NON_NULL)
@Relation(collectionRelation = "rides", itemRelation = "ride")
public class RideResponse extends RepresentationModel<RideResponse> {
    @Schema(description = "Уникальный идентификатор поездки", example = "1")
    private final UUID id;

    @Schema(description = "Водитель")
    private final UserResponse driver;

    @Schema(description = "Место отправления", example = "Москва")
    private final String departureCity;

    @Schema(description = "Место прибытия", example = "Санкт-Петербург")
    private final String arrivalCity;

    @Schema(description = "Время отправления", example = "2026-03-16T18:07:08")
    private final LocalDateTime departureTime;

    @Schema(description = "Время прибытия", example = "2026-03-17T02:07:08")
    private final LocalDateTime arrivalTime;

    @Schema(description = "Количество мест в автомобиле", example = "4")
    private final Integer totalSeats;

    @Schema(description = "Свободное количество мест на момент просмотра объявления", example = "2")
    private final Integer freeSeats;

    @Schema(description = "Статус поездки", example = "ACTIVE")
    private final RideStatus status;

    @Schema(description = "Цена поездки", example = "1000")
    private final Integer price;
}
