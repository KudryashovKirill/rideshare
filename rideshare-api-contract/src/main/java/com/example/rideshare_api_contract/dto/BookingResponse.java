package com.example.rideshare_api_contract.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.server.core.Relation;

import java.util.UUID;

/**
 * Данные бронирования в ответе API.
 *
 * Расширяет RepresentationModel для поддержки HATEOAS-ссылок — поэтому здесь
 * обычный класс с Lombok, а не record (record не может расширять классы).
 * Поля со значением null не попадают в JSON ответа.
 */
@Schema(description = "Информация о бронировании поездки")
@Getter
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
@EqualsAndHashCode(callSuper = false)
@Relation(collectionRelation = "bookings", itemRelation = "booking")
public class BookingResponse extends RepresentationModel<BookingResponse> {
    @Schema(description = "Уникальный идентификатор бронирования", example = "1")
    private final UUID id;

    @Schema(description = "Поездка, на которую претендует пользователь")
    private final RideResponse ride;

    @Schema(description = "Пользователь, который претендует на поездку")
    private final UserResponse passenger;

    @Schema(description = "Статус поездки", example = "CONFIRMED")
    private final BookingStatus status;

    @Schema(description = "Количество бронируемых мест", example = "2")
    private final Integer requestedSeats;
}
