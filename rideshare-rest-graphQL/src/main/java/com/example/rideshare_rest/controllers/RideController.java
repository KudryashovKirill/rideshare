package com.example.rideshare_rest.controllers;

import com.example.rideshare_api_contract.dto.*;
import com.example.rideshare_api_contract.endpoints.RideApi;
import com.example.rideshare_api_contract.exceptions.ResourceNotFoundException;
import com.example.rideshare_rest.assemblers.BookingModelAssembler;
import com.example.rideshare_rest.assemblers.RideModelAssembler;
import com.example.rideshare_rest.client.AuditClient;
import com.example.rideshare_rest.service.RideService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PagedResourcesAssembler;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.PagedModel;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
public class RideController implements RideApi {
    private final RideService rideService;
    private final RideModelAssembler rideModelAssembler;
    private final BookingModelAssembler bookingModelAssembler;
    private final PagedResourcesAssembler<RideResponse> pagedResourcesRideAssembler;
    private final PagedResourcesAssembler<BookingResponse> pagedResourcesBookingAssembler;
    private final AuditClient auditClient;

    @Autowired
    public RideController(RideService rideService,
                          RideModelAssembler rideModelAssembler,
                          BookingModelAssembler bookingModelAssembler,
                          PagedResourcesAssembler<RideResponse> pagedResourcesRideAssembler,
                          PagedResourcesAssembler<BookingResponse> pagedResourcesBookingAssembler,
                          AuditClient auditClient) {
        this.rideService = rideService;
        this.rideModelAssembler = rideModelAssembler;
        this.bookingModelAssembler = bookingModelAssembler;
        this.pagedResourcesRideAssembler = pagedResourcesRideAssembler;
        this.pagedResourcesBookingAssembler = pagedResourcesBookingAssembler;
        this.auditClient = auditClient;
    }

    @Override
    @PreAuthorize("hasRole('READER')")
    public PagedModel<EntityModel<RideResponse>> getAllRides(UUID driverId, String departureCity, String arrivalCity,
                                                             Integer freeSeats, int page, int size) {
        PagedResponse<RideResponse> paged = rideService.getAllRides(driverId, departureCity, arrivalCity,
                freeSeats, page, size);
        Page<RideResponse> springPage = new PageImpl<>(
                paged.content(),
                PageRequest.of(paged.pageNumber(), paged.pageSize()),
                paged.totalElements()
        );
        return pagedResourcesRideAssembler.toModel(springPage, rideModelAssembler);
    }

    @Override
    @PreAuthorize("hasRole('READER')")
    public EntityModel<RideResponse> getRideById(UUID id) {
        return rideModelAssembler.toModel(rideService.getRideById(id));
    }

    @Override
    @PreAuthorize("hasRole('EDITOR')")
    public ResponseEntity<EntityModel<RideResponse>> createRide(RideRequest request) {
        RideResponse created = rideService.create(request);
        EntityModel<RideResponse> model = rideModelAssembler.toModel(created);
        return ResponseEntity
                .created(model.getRequiredLink("self").toUri())
                .body(model);
    }

    @Override
    @PreAuthorize("hasRole('EDITOR')")
    public EntityModel<RideResponse> updateRide(UUID id, UpdateRideRequest request) {
        return rideModelAssembler.toModel(rideService.updateRide(id, request));
    }

    @Override
    @PreAuthorize("hasRole('EDITOR')")
    public EntityModel<RideResponse> patchRide(UUID id, PatchRideRequest request) {
        return rideModelAssembler.toModel(rideService.patchRide(id, request));
    }

    @Override
    @PreAuthorize("hasRole('EDITOR')")
    public EntityModel<RideResponse> patchRideStatus(UUID id, RideStatus status) {
        return rideModelAssembler.toModel(rideService.patchRideStatus(id, status));
    }

    @Override
    @PreAuthorize("hasRole('OPERATOR')")
    public void deleteRide(UUID id) {
        rideService.delete(id);
    }

    @Override
    @PreAuthorize("hasRole('EDITOR')")
    public PagedModel<EntityModel<BookingResponse>> getAllBookingsByRideId(UUID rideId, int page, int size) {
        PagedResponse<BookingResponse> paged = rideService.getAllBookingsByRideId(rideId, page, size);
        Page<BookingResponse> springPage = new PageImpl<>(
                paged.content(),
                PageRequest.of(paged.pageNumber(), paged.pageSize()),
                paged.totalElements()
        );
        return pagedResourcesBookingAssembler.toModel(springPage, bookingModelAssembler);
    }

    @GetMapping("/{id}/audit")
    @PreAuthorize("hasRole('READER')")
    public ResponseEntity<?> getRideAudit(@PathVariable UUID id) {
        var ride = rideService.getRideById(id);

        if (ride == null) {
            throw new ResourceNotFoundException("Ride with id " + id + " not found", id);
        }
        Object auditData = auditClient.getRideAudit(id);
        return ResponseEntity.ok(auditData);
    }
}