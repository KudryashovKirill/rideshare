package com.example.rideshare_rest.controllers;

import com.example.rideshare_api_contract.dto.RideRequest;
import com.example.rideshare_api_contract.dto.RideResponse;
import com.example.rideshare_rest.assemblers.RideModelAssembler;
import com.example.rideshare_rest.service.IdempotentRideService;
import jakarta.validation.Valid;
import org.springframework.hateoas.EntityModel;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.util.UUID;

@RestController
public class IdempotentRideController {

    private final IdempotentRideService idempotentRideService;
    private final RideModelAssembler rideModelAssembler;

    public IdempotentRideController(IdempotentRideService idempotentRideService,
                                    RideModelAssembler rideModelAssembler) {
        this.idempotentRideService = idempotentRideService;
        this.rideModelAssembler = rideModelAssembler;
    }

    @PostMapping("/api/rides/idempotent")
    @PreAuthorize("hasRole('EDITOR')")
    public ResponseEntity<EntityModel<RideResponse>> createRideIdempotent(
            Principal principal,
            @RequestHeader(value = "Idempotency-Key", required = false) String rawKey,
            @Valid @RequestBody RideRequest request) {

        if (rawKey == null || !rawKey.matches("(?i)^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}$")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Заголовок Idempotency-Key обязателен и должен быть полным UUID без кавычек");
        }

        var result = idempotentRideService.create(principal.getName(), UUID.fromString(rawKey), request);
        EntityModel<RideResponse> model = rideModelAssembler.toModel(result.ride());

        return ResponseEntity
                .created(model.getRequiredLink("self").toUri())
                .header("Idempotency-Replayed", Boolean.toString(result.replayed()))
                .body(model);
    }
}