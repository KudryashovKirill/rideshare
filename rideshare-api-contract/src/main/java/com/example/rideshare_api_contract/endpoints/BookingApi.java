package com.example.rideshare_api_contract.endpoints;

import com.example.rideshare_api_contract.config.RideShareApiContract;
import com.example.rideshare_api_contract.dto.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * Контракт API для управления бронированиями.
 * Реализующий контроллер в сервисе должен имплементировать этот интерфейс.
 */
@Tag(name = "bookings", description = "Управления бронированиями поездок")
@RequestMapping(
        value = "/api/bookings",
        produces = MediaType.APPLICATION_JSON_VALUE
)
public interface BookingApi {
    @Operation(
            summary = "Список броней",
            description = "Возвращает постраничный список броней с HATEOAS-ссылками. "
                    + "Ссылки prev/next позволяют клиенту навигировать по страницам без знания офсетов.",
            security = @SecurityRequirement(name = RideShareApiContract.SECURITY_SCHEME_BEARER)
    )
    @ApiResponse(responseCode = "200", description = "Список броней")
    @GetMapping
    PagedModel<EntityModel<BookingResponse>> getAllBookings(
            @Parameter(description = "Фильтр по статусу бронирования", example = "CONFIRMED")
            @RequestParam(required = false) BookingStatus status,
            @Parameter(description = "Номер страницы", example = "0") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Размер страницы", example = "20") @RequestParam(defaultValue = "20") int size
    );

    @Operation(
            summary = "Получить детали бронирования",
            security = @SecurityRequirement(name = RideShareApiContract.SECURITY_SCHEME_BEARER)
    )
    @ApiResponse(responseCode = "200", description = "Заявка найдена")
    @ApiResponse(responseCode = "404", description = "Заявка не найдена",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping("/{id}")
    EntityModel<BookingResponse> getBookingById(@PathVariable UUID id);

    @Operation(
            summary = "Забронировать место",
            description = "Пассажир создает запрос на бронирование. Статус по умолчанию — PENDING.",
            security = @SecurityRequirement(name = RideShareApiContract.SECURITY_SCHEME_BEARER)
    )
    @ApiResponse(responseCode = "201", description = "Заявка создана")
    @ApiResponse(responseCode = "400", description = "Ошибка валидации или нет свободных мест")
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    ResponseEntity<EntityModel<BookingResponse>> createBooking(@Valid @RequestBody BookingRequest request);

    @Operation(
            summary = "Полное обновление бронирования (PUT)",
            description = "Заменяет все поля бронирования. Для обновления отдельных полей используйте PATCH.",
            security = @SecurityRequirement(name = RideShareApiContract.SECURITY_SCHEME_BEARER)
    )
    @ApiResponse(responseCode = "200", description = "Бронирование обновлёно")
    @ApiResponse(responseCode = "400", description = "Ошибка валидации",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Бронирование не найдено",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    EntityModel<BookingResponse> updateBooking(
            @Parameter(description = "ID бронирования", required = true) @PathVariable UUID id,
            @Valid @RequestBody UpdateBookingRequest request
    );


    @Operation(
            summary = "Частичное обновление брони (PATCH)",
            description = """
                    Обновляет только переданные поля (семантика JSON Merge Patch, RFC 7396).
                    Непереданные поля остаются без изменений.
                    """,
            security = @SecurityRequirement(name = RideShareApiContract.SECURITY_SCHEME_BEARER)
    )
    @ApiResponse(responseCode = "200", description = "Бронь обновлена")
    @ApiResponse(responseCode = "400", description = "Ошибка валидации",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Бронь не найдена",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @PatchMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    EntityModel<BookingResponse> patchBooking(@Parameter(description = "ID брони", required = true)
                                              @PathVariable UUID id, @Valid @RequestBody PatchBookingRequest request);

    @Operation(
            summary = "Частичное обновление брони(только статус) (PATCH)",
            description = """
                    Обновляет только переданный статус брони (семантика JSON Merge Patch, RFC 7396).
                    """,
            security = @SecurityRequirement(name = RideShareApiContract.SECURITY_SCHEME_BEARER)
    )
    @ApiResponse(responseCode = "200", description = "Статус брони обновлен")
    @ApiResponse(responseCode = "400", description = "Ошибка валидации",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Бронь не найдена",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @PatchMapping(value = "/{id}/status")
    EntityModel<BookingResponse> patchBookingStatus(@Parameter(description = "ID брони", required = true)
                                                    @PathVariable UUID id, @RequestParam BookingStatus status);

    @Operation(
            summary = "Удалить бронь",
            security = @SecurityRequirement(name = RideShareApiContract.SECURITY_SCHEME_BEARER)
    )
    @ApiResponse(responseCode = "204", description = "Бронь отменена")
    @ApiResponse(responseCode = "404", description = "Бронь не найдена")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteBooking(
            @Parameter(description = "ID брони", required = true)
            @PathVariable UUID id
    );
}
