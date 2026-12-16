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
 * Контракт API для управления пользователями.
 * Реализующий контроллер в сервисе должен имплементировать этот интерфейс.
 */
@Tag(name = "users", description = "управление пользователями")
@RequestMapping(value = "/api/users", produces = MediaType.APPLICATION_JSON_VALUE)
public interface UserApi {
    @Operation(
            summary = "Список пользователей",
            description = "Возвращает постраничный список пользователей с HATEOAS-ссылками. "
                    + "Ссылки prev/next позволяют клиенту навигировать по страницам без знания офсетов.",
            security = @SecurityRequirement(name = RideShareApiContract.SECURITY_SCHEME_BEARER)
    )
    @ApiResponse(responseCode = "200", description = "Список пользователей")
    @GetMapping
    PagedModel<EntityModel<UserResponse>> getAllUsers(
            @Parameter(description = "Номер страницы", example = "0") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Размер страницы", example = "20") @RequestParam(defaultValue = "20") int size
    );

    @Operation(
            summary = "Получить пользователя по ID",
            description = "Возвращает данные пользователя по ID",
            security = @SecurityRequirement(name = RideShareApiContract.SECURITY_SCHEME_BEARER)
    )
    @ApiResponse(responseCode = "200", description = "Пользователь найден")
    @ApiResponse(responseCode = "404", description = "Пользователь не найден",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping("/{id}")
    EntityModel<UserResponse> getUserById(
            @Parameter(description = "ID пользователя", required = true) @PathVariable UUID id
    );

    @Operation(
            summary = "Создать пользователя",
            security = @SecurityRequirement(name = RideShareApiContract.SECURITY_SCHEME_BEARER)
    )
    @ApiResponse(responseCode = "201", description = "Пользователь создан, Location header содержит Uri нового ресурса")
    @ApiResponse(responseCode = "400", description = "Ошибка валидации",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    ResponseEntity<EntityModel<UserResponse>> createUser(@Valid @RequestBody UserRequest request);

    @Operation(
            summary = "Полное обновление пользователя (PUT)",
            description = "Заменяет все поля пользователя. Для обновления отдельных полей используйте PATCH.",
            security = @SecurityRequirement(name = RideShareApiContract.SECURITY_SCHEME_BEARER)
    )
    @ApiResponse(responseCode = "200", description = "Пользователь обновлён")
    @ApiResponse(responseCode = "400", description = "Ошибка валидации",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Пользователь не найден",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    EntityModel<UserResponse> updateUser(
            @Parameter(description = "ID пользователя", required = true) @PathVariable UUID id,
            @Valid @RequestBody UserRequest request
    );

    @Operation(
            summary = "Частичное обновление пользователя (PATCH)",
            description = """
                    Обновляет только переданные поля (семантика JSON Merge Patch, RFC 7396).
                    Непереданные поля остаются без изменений.
                    """,
            security = @SecurityRequirement(name = RideShareApiContract.SECURITY_SCHEME_BEARER)
    )
    @ApiResponse(responseCode = "200", description = "Пользователь обновлён")
    @ApiResponse(responseCode = "400", description = "Ошибка валидации",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Пользователь не найден",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @PatchMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    EntityModel<UserResponse> patchUser(
            @Parameter(description = "ID пользователя", required = true) @PathVariable UUID id,
            @Valid @RequestBody PatchUserRequest request
    );

    @Operation(
            summary = "Удалить пользователя",
            description = "Удаляет пользователя и все его поездки и бронирования (каскадное удаление).",
            security = @SecurityRequirement(name = RideShareApiContract.SECURITY_SCHEME_BEARER)
    )
    @ApiResponse(responseCode = "204", description = "Пользователь удалён")
    @ApiResponse(responseCode = "404", description = "Пользователь не найден",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteUser(
            @Parameter(description = "ID пользователя", required = true) @PathVariable UUID id
    );

    @Operation(
            summary = "Поездки пользователя как водителя (суб-ресурс)",
            description = """
                    Возвращает постраничный список поездок, созданных данным пользователем (как водителем).
                    Это суб-ресурс (концепция REST): /users/{id}/driverRides.
                    Эквивалентен GET /rides?driverId={id}, но точнее отражает иерархию.
                    """,
            security = @SecurityRequirement(name = RideShareApiContract.SECURITY_SCHEME_BEARER)
    )
    @ApiResponse(responseCode = "200", description = "Список поездок получен")
    @ApiResponse(responseCode = "404", description = "Пользователь не найден",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping("/{id}/driverRides")
    PagedModel<EntityModel<RideResponse>> getRidesByDriver(
            @Parameter(description = "ID пользователя (водителя)", required = true)
            @PathVariable UUID id,
            @Parameter(description = "Номер страницы (0..N)", example = "0")
            @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Размер страницы", example = "20")
            @RequestParam(defaultValue = "20") int size
    );

    @Operation(
            summary = "Поездки пользователя как пассажира (суб-ресурс)",
            description = """
                    Возвращает постраничный список поездок, совершенных пользователем (как пассажиром).
                    Это суб-ресурс (концепция REST): /users/{id}/passengerRides.
                    """,
            security = @SecurityRequirement(name = RideShareApiContract.SECURITY_SCHEME_BEARER)
    )
    @ApiResponse(responseCode = "200", description = "Список поездок получен")
    @ApiResponse(responseCode = "404", description = "Пользователь не найден",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping("/{id}/passengerRides")
    PagedModel<EntityModel<RideResponse>> getRidesAsPassenger(
            @Parameter(description = "ID пользователя", required = true)
            @PathVariable UUID id,
            @Parameter(description = "Номер страницы (0..N)", example = "0")
            @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Размер страницы", example = "20")
            @RequestParam(defaultValue = "20") int size
    );

    @Operation(
            summary = "Заявки пользователя (суб-ресурс)",
            description = """
                    Возвращает постраничный список заявок, созданных пользователем (как пассажиром).
                    Это суб-ресурс (концепция REST): /users/{id}/bookings.
                    Эквивалентен GET /bookings?passengerId={id}, но точнее отражает иерархию.
                    """,
            security = @SecurityRequirement(name = RideShareApiContract.SECURITY_SCHEME_BEARER)
    )
    @ApiResponse(responseCode = "200", description = "Список заявок получен")
    @ApiResponse(responseCode = "404", description = "Пользователь не найден",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping("/{id}/bookings")
    PagedModel<EntityModel<BookingResponse>> getAllBookingsByUserId(
            @Parameter(description = "ID пользователя", required = true) @PathVariable UUID id,
            @Parameter(description = "Номер страницы (0...N)", example = "0") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Размер страницы", example = "20") @RequestParam(defaultValue = "20") int size);
}
