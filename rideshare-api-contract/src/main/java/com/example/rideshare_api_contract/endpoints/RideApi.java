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
 * Контракт API для управления поездками.
 * Реализующий контроллер в сервисе должен имплементировать этот интерфейс.
 */
@Tag(name = "rides", description = "Управление поездками")
@RequestMapping(
        value = "/api/rides",
        produces = MediaType.APPLICATION_JSON_VALUE
)
public interface RideApi {
    @Operation(
            summary = "Список поездок",
            description = "Возвращает постраничный список поездок с HATEOAS-ссылками. "
                    + "Ссылки prev/next позволяют клиенту навигировать по страницам без знания офсетов.",
            security = @SecurityRequirement(name = RideShareApiContract.SECURITY_SCHEME_BEARER)
    )
    @ApiResponse(responseCode = "200", description = "Список поездок")
    @GetMapping
    PagedModel<EntityModel<RideResponse>> getAllRides(
            @Parameter(description = "Фильтр по ID водителя")
            @RequestParam(required = false) UUID driverId,
            @Parameter(description = "Фильтр по городу отправления", example = "Москва")
            @RequestParam(required = false) String departureCity,
            @Parameter(description = "Фильтр по городу прибытия", example = "Москва")
            @RequestParam(required = false) String arrivalCity,
            @Parameter(description = "Фильтра по количеству свободных мест", example = "3")
            @RequestParam(required = false) Integer freeSeats,
            @Parameter(description = "Номер страницы", example = "0") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Размер страницы", example = "20") @RequestParam(defaultValue = "20") int size
    );

    @Operation(
            summary = "Получить поездку по ID",
            security = @SecurityRequirement(name = RideShareApiContract.SECURITY_SCHEME_BEARER)
    )
    @ApiResponse(responseCode = "200", description = "Поездка найдена")
    @ApiResponse(responseCode = "404", description = "Поездка не найдена",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping("/{id}")
    EntityModel<RideResponse> getRideById(
            @Parameter(description = "ID поездки", required = true) @PathVariable UUID id
    );

    @Operation(
            summary = "Создать поездку",
            security = @SecurityRequirement(name = RideShareApiContract.SECURITY_SCHEME_BEARER)
    )
    @ApiResponse(responseCode = "201", description = "Поездка создана. Location header содержит URI нового ресурса.")
    @ApiResponse(responseCode = "400", description = "Ошибка валидации",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    ResponseEntity<EntityModel<RideResponse>> createRide(@Valid @RequestBody RideRequest request);

    @Operation(
            summary = "Полное обновление поездки (PUT)",
            description = "Заменяет все поля поездки. Для обновления отдельных полей используйте PATCH.",
            security = @SecurityRequirement(name = RideShareApiContract.SECURITY_SCHEME_BEARER)
    )
    @ApiResponse(responseCode = "200", description = "Поездка обновлёна")
    @ApiResponse(responseCode = "400", description = "Ошибка валидации",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Поездка не найдена",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    EntityModel<RideResponse> updateRide(
            @Parameter(description = "ID поездки", required = true) @PathVariable UUID id,
            @Valid @RequestBody UpdateRideRequest request
    );

    @Operation(
            summary = "Частичное обновление поездки (PATCH)",
            description = """
                    Обновляет только переданные поля (семантика JSON Merge Patch, RFC 7396).
                    Непереданные поля остаются без изменений.
                    """,
            security = @SecurityRequirement(name = RideShareApiContract.SECURITY_SCHEME_BEARER)
    )
    @ApiResponse(responseCode = "200", description = "Поездка обновлена")
    @ApiResponse(responseCode = "400", description = "Ошибка валидации",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Поездка не найдена",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @PatchMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    EntityModel<RideResponse> patchRide(@Parameter(description = "ID поездки", required = true)
                                        @PathVariable UUID id, @Valid @RequestBody PatchRideRequest request);

    @Operation(
            summary = "Частичное обновление поездки(только статус) (PATCH)",
            description = """
                    Обновляет только переданный статус поездки (семантика JSON Merge Patch, RFC 7396).
                    """,
            security = @SecurityRequirement(name = RideShareApiContract.SECURITY_SCHEME_BEARER)
    )
    @ApiResponse(responseCode = "200", description = "Статус поездки обновлен")
    @ApiResponse(responseCode = "400", description = "Ошибка валидации",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Поездка не найдена",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @PatchMapping(value = "/{id}/status")
    EntityModel<RideResponse> patchRideStatus(@Parameter(description = "ID поездки", required = true)
                                              @PathVariable UUID id, @RequestParam RideStatus status);

    @Operation(
            summary = "Удалить поездку",
            security = @SecurityRequirement(name = RideShareApiContract.SECURITY_SCHEME_BEARER)
    )
    @ApiResponse(responseCode = "204", description = "Поездка отменена")
    @ApiResponse(responseCode = "404", description = "Поездка не найдена")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteRide(
            @Parameter(description = "ID поездки", required = true)
            @PathVariable UUID id
    );

    @Operation(
            summary = "Бронирования по id поездки (суб-ресурс)",
            description = """
                    Возвращает постраничный список бронирований, относящихся к поездке.
                    Это суб-ресурс (концепция REST): /rides/{id}/bookings.
                    Эквивалентен GET /bookings?riderId={id}, но точнее отражает иерархию.
                    """,
            security = @SecurityRequirement(name = RideShareApiContract.SECURITY_SCHEME_BEARER)
    )
    @ApiResponse(responseCode = "200", description = "Бронирования получены")
    @ApiResponse(responseCode = "404", description = "Поездка не найдена",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ResponseStatus(HttpStatus.OK)
    @GetMapping("/{rideId}/bookings")
    PagedModel<EntityModel<BookingResponse>> getAllBookingsByRideId(
            @Parameter(description = "Идентификатор поездки", required = true)
            @PathVariable UUID rideId,
            @Parameter(description = "Номер страницы", example = "0") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Размер страницы", example = "20") @RequestParam(defaultValue = "20") int size
    );
}
