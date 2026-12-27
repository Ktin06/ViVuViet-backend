package com.example.vivuviet.controller.company;

import com.example.vivuviet.dto.request.BaseRequest;
import com.example.vivuviet.dto.request.trip.AssignTripRequest;
import com.example.vivuviet.dto.request.trip.CancelTripRequest;
import com.example.vivuviet.dto.request.trip.CreateTripRequest;
import com.example.vivuviet.dto.request.trip.UpdateTripRequest;
import com.example.vivuviet.dto.response.BaseResponse;
import com.example.vivuviet.dto.response.trip.TripDetailResponse;
import com.example.vivuviet.dto.response.trip.TripFormOptionsResponse;
import com.example.vivuviet.dto.response.trip.TripResponse;
import com.example.vivuviet.security.CompanyAuthorization;
import com.example.vivuviet.service.trip.TripService;
import com.example.vivuviet.util.Enums.TripStatus;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/bus-companies/{companyId}/trips")
@RequiredArgsConstructor
public class CompanyTripController {

    private final TripService tripService;

    @GetMapping
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<List<TripResponse>> listTrips(
            @PathVariable UUID companyId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) TripStatus status,
            @RequestParam(required = false) UUID routeId,
            @RequestParam(required = false) String assignmentStatus
    ) {
        return BaseResponse.ok(tripService.listCompanyTrips(companyId, date, status, routeId, assignmentStatus));
    }

    @GetMapping("/form-options")
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<TripFormOptionsResponse> getFormOptions(@PathVariable UUID companyId) {
        return BaseResponse.ok(tripService.getFormOptions(companyId));
    }

    @GetMapping("/{tripId}")
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<TripDetailResponse> getTripDetail(
            @PathVariable UUID companyId,
            @PathVariable UUID tripId
    ) {
        return BaseResponse.ok(tripService.getCompanyTripDetail(companyId, tripId));
    }

    @PostMapping
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<TripResponse> createTrip(
            @PathVariable UUID companyId,
            @Valid @RequestBody BaseRequest<CreateTripRequest> request,
            Authentication authentication
    ) {
        return BaseResponse.ok(tripService.createTrip(
                companyId, request.getWsRequest(), CompanyAuthorization.requireUser(authentication)));
    }

    @PatchMapping("/{tripId}")
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<TripResponse> updateTrip(
            @PathVariable UUID companyId,
            @PathVariable UUID tripId,
            @Valid @RequestBody BaseRequest<UpdateTripRequest> request,
            Authentication authentication
    ) {
        return BaseResponse.ok(tripService.updateTrip(
                companyId, tripId, request.getWsRequest(), CompanyAuthorization.requireUser(authentication)));
    }

    @PutMapping("/{tripId}/assignment")
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<TripResponse.AssignmentSummary> assignTrip(
            @PathVariable UUID companyId,
            @PathVariable UUID tripId,
            @Valid @RequestBody BaseRequest<AssignTripRequest> request,
            Authentication authentication
    ) {
        return BaseResponse.ok(tripService.assignTrip(
                companyId, tripId, request.getWsRequest(), CompanyAuthorization.requireUser(authentication)));
    }

    @PostMapping("/{tripId}/publish")
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<TripResponse> publishTrip(
            @PathVariable UUID companyId,
            @PathVariable UUID tripId,
            Authentication authentication
    ) {
        return BaseResponse.ok(tripService.publishTrip(
                companyId, tripId, CompanyAuthorization.requireUser(authentication)));
    }

    @PostMapping("/{tripId}/cancel")
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<TripResponse> cancelTrip(
            @PathVariable UUID companyId,
            @PathVariable UUID tripId,
            @Valid @RequestBody BaseRequest<CancelTripRequest> request,
            Authentication authentication
    ) {
        return BaseResponse.ok(tripService.cancelTrip(
                companyId, tripId, request.getWsRequest(), CompanyAuthorization.requireUser(authentication)));
    }

    @DeleteMapping("/{tripId}")
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<Void> deleteTrip(
            @PathVariable UUID companyId,
            @PathVariable UUID tripId
    ) {
        tripService.deleteTrip(companyId, tripId);
        return BaseResponse.ok();
    }
}
