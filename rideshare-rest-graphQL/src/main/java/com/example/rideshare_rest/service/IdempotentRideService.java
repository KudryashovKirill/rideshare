package com.example.rideshare_rest.service;

import com.example.rideshare_api_contract.dto.RideRequest;
import com.example.rideshare_api_contract.dto.RideResponse;
import com.example.rideshare_api_contract.dto.RideStatus;
import com.example.rideshare_api_contract.dto.UserResponse;
import tools.jackson.databind.ObjectMapper;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;

@Service
public class IdempotentRideService {

    private static final String OPERATION = "create-ride-v1";

    private final JdbcTemplate jdbc;
    private final RideService rideService;
    private final ObjectMapper objectMapper;

    public IdempotentRideService(JdbcTemplate jdbc, RideService rideService, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.rideService = rideService;
        this.objectMapper = objectMapper;
    }

    public record Result(RideResponse ride, boolean replayed) {}

    private record Stored(String fingerprint, String state, UUID rideId, String payload, boolean expired) {}

    public record RideSnapshot(
            UUID id,
            UUID driverId,
            String driverFirstName,
            String driverLastName,
            String driverEmail,
            String departureCity,
            String arrivalCity,
            String departureTime,
            String arrivalTime,
            Integer totalSeats,
            Integer freeSeats,
            String status,
            Integer price
    ) {
        static RideSnapshot from(RideResponse r) {
            UserResponse d = r.getDriver();
            return new RideSnapshot(
                    r.getId(),
                    d != null ? d.getId() : null,
                    d != null ? d.getFirstName() : null,
                    d != null ? d.getLastName() : null,
                    d != null ? d.getEmail() : null,
                    r.getDepartureCity(),
                    r.getArrivalCity(),
                    r.getDepartureTime() != null ? r.getDepartureTime().toString() : null,
                    r.getArrivalTime() != null ? r.getArrivalTime().toString() : null,
                    r.getTotalSeats(),
                    r.getFreeSeats(),
                    r.getStatus() != null ? r.getStatus().name() : null,
                    r.getPrice()
            );
        }

        RideResponse toResponse() {
            UserResponse driver = driverId != null ? UserResponse.builder()
                    .id(driverId)
                    .firstName(driverFirstName)
                    .lastName(driverLastName)
                    .email(driverEmail)
                    .build() : null;

            return RideResponse.builder()
                    .id(id)
                    .driver(driver)
                    .departureCity(departureCity)
                    .arrivalCity(arrivalCity)
                    .departureTime(departureTime != null ? LocalDateTime.parse(departureTime) : null)
                    .arrivalTime(arrivalTime != null ? LocalDateTime.parse(arrivalTime) : null)
                    .totalSeats(totalSeats)
                    .freeSeats(freeSeats)
                    .status(status != null ? RideStatus.valueOf(status) : null)
                    .price(price)
                    .build();
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, timeout = 3)
    public Result create(String principal, UUID key, RideRequest request) {
        if (principal == null || principal.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "В токене отсутствует идентификатор пользователя");
        }

        jdbc.execute("SET LOCAL lock_timeout = '1000ms'");
        jdbc.execute("SET LOCAL statement_timeout = '2000ms'");

        String canonical = String.join("|",
                request.driverId().toString(),
                request.departureCity().trim().toLowerCase(Locale.ROOT),
                request.arrivalCity().trim().toLowerCase(Locale.ROOT),
                request.departureTime().toString(),
                request.arrivalTime().toString(),
                String.valueOf(request.totalSeats()),
                String.valueOf(request.freeSeats()),
                String.valueOf(request.price())
        );
        String fingerprint = fingerprint(canonical);

        int claimed;
        try {
            claimed = jdbc.update("""
                INSERT INTO ride_idempotency(principal_id, operation, operation_key, request_fingerprint, state)
                VALUES (?, ?, ?, ?, 'IN_PROGRESS') ON CONFLICT DO NOTHING
                """, principal, OPERATION, key, fingerprint);
        } catch (DataAccessException failure) {
            if (failure.getMostSpecificCause() instanceof SQLException sql && "55P03".equals(sql.getSQLState())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Конкурирующий запрос с этим ключом ещё выполняется; повторите позже");
            }
            throw failure;
        }

        if (claimed == 0) {
            Stored stored = jdbc.queryForObject("""
                SELECT request_fingerprint, state, ride_id, response_payload,
                       expires_at <= clock_timestamp() AS expired
                FROM ride_idempotency
                WHERE principal_id = ? AND operation = ? AND operation_key = ?
                """, (row, idx) -> new Stored(
                    row.getString("request_fingerprint"),
                    row.getString("state"),
                    row.getObject("ride_id", UUID.class),
                    row.getString("response_payload"),
                    row.getBoolean("expired")
            ), principal, OPERATION, key);

            if (stored == null) {
                throw new IllegalStateException("Запись ключа не найдена после конфликта вставки");
            }
            if (stored.expired()) {
                throw new ResponseStatusException(HttpStatus.GONE, "Срок действия ключа идемпотентности истёк");
            }
            if (!stored.fingerprint().equals(fingerprint)) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                        "Ключ идемпотентности уже использован с другими параметрами поездки");
            }
            if (!"COMPLETED".equals(stored.state())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Операция с этим ключом ещё выполняется");
            }

            return new Result(deserialize(stored.payload()), true);
        }

        RideResponse created = rideService.create(request);

        int completed = jdbc.update("""
            UPDATE ride_idempotency
            SET state = 'COMPLETED', ride_id = ?, response_payload = ?
            WHERE principal_id = ? AND operation = ? AND operation_key = ?
            """, created.getId(), serialize(created), principal, OPERATION, key);

        if (completed != 1) {
            throw new IllegalStateException("Не удалось зафиксировать результат идемпотентной операции");
        }

        return new Result(created, false);
    }

    private String serialize(RideResponse response) {
        try {
            return objectMapper.writeValueAsString(RideSnapshot.from(response));
        } catch (Exception e) {
            throw new IllegalStateException("Ошибка сериализации слепка ответа поездки", e);
        }
    }

    private RideResponse deserialize(String json) {
        try {
            return objectMapper.readValue(json, RideSnapshot.class).toResponse();
        } catch (Exception e) {
            throw new IllegalStateException("Ошибка десериализации слепка ответа поездки", e);
        }
    }

    static String fingerprint(String data) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(data.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("JDK обязан поддерживать SHA-256", e);
        }
    }
}