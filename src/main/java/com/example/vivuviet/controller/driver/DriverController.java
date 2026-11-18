package com.example.vivuviet.controller.driver;

import com.example.vivuviet.dto.request.BaseRequest;
import com.example.vivuviet.dto.request.driver.CollectPaymentRequest;
import com.example.vivuviet.dto.request.driver.CreateIncidentRequest;
import com.example.vivuviet.dto.request.driver.RejectTripRequest;
import com.example.vivuviet.dto.request.driver.UpdateAssignmentStatusRequest;
import com.example.vivuviet.dto.request.driver.UpdateDriverProfileRequest;
import com.example.vivuviet.dto.request.driver.UpdatePassengerStatusRequest;
import com.example.vivuviet.dto.request.driver.UpdateTripStatusRequest;
import com.example.vivuviet.dto.response.BaseResponse;
import com.example.vivuviet.dto.response.booking.TicketResponse;
import com.example.vivuviet.dto.response.driver.CompanyDriverResponse;
import com.example.vivuviet.dto.response.driver.DriverTripResponse;
import com.example.vivuviet.dto.response.driver.DriverVehicleOverviewResponse;
import com.example.vivuviet.security.CompanyAuthorization;
import com.example.vivuviet.service.driver.DriverService;
import com.example.vivuviet.util.Enums.TripStatus;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/me")
@RequiredArgsConstructor
public class DriverController {

    private final DriverService driverService;

    @GetMapping("/driver-profile")
    public BaseResponse<CompanyDriverResponse> getMyProfile(Authentication authentication) {
        return BaseResponse.ok(driverService.getMyDriverProfile(CompanyAuthorization.requireUser(authentication)));
    }

    @PatchMapping("/driver-profile")
    public BaseResponse<CompanyDriverResponse> updateMyProfile(
            Authentication authentication,
            @Valid @RequestBody BaseRequest<UpdateDriverProfileRequest> request
    ) {
        return BaseResponse.ok(driverService.updateMyDriverProfile(
                CompanyAuthorization.requireUser(authentication), request.getWsRequest()));
    }

    @GetMapping("/driver-trips")
    public BaseResponse<List<DriverTripResponse>> listMyTrips(
            Authentication authentication,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) TripStatus status
    ) {
        return BaseResponse.ok(driverService.listMyDriverTrips(
                CompanyAuthorization.requireUser(authentication), from, to, status));
    }

    @GetMapping("/driver-trips/{tripId}")
    public BaseResponse<DriverTripResponse> getMyTripDetail(
            Authentication authentication,
            @PathVariable UUID tripId
    ) {
        return BaseResponse.ok(driverService.getMyDriverTripDetail(
                CompanyAuthorization.requireUser(authentication), tripId));
    }

    @PostMapping("/driver-trips/{tripId}/accept")
    public BaseResponse<DriverTripResponse> acceptTrip(
            Authentication authentication,
            @PathVariable UUID tripId
    ) {
        return BaseResponse.ok(driverService.acceptTrip(
                CompanyAuthorization.requireUser(authentication), tripId));
    }

    @PostMapping("/driver-trips/{tripId}/reject")
    public BaseResponse<DriverTripResponse> rejectTrip(
            Authentication authentication,
            @PathVariable UUID tripId,
            @Valid @RequestBody BaseRequest<RejectTripRequest> request
    ) {
        return BaseResponse.ok(driverService.rejectTrip(
                CompanyAuthorization.requireUser(authentication), tripId, request.getWsRequest()));
    }

    @PatchMapping("/driver-trips/{tripId}/assignment-status")
    public BaseResponse<DriverTripResponse> updateAssignmentStatus(
            Authentication authentication,
            @PathVariable UUID tripId,
            @Valid @RequestBody BaseRequest<UpdateAssignmentStatusRequest> request
    ) {
        return BaseResponse.ok(driverService.updateAssignmentStatus(
                CompanyAuthorization.requireUser(authentication), tripId, request.getWsRequest()));
    }

    @PatchMapping("/driver-trips/{tripId}/status")
    public BaseResponse<DriverTripResponse> updateTripStatus(
            Authentication authentication,
            @PathVariable UUID tripId,
            @Valid @RequestBody BaseRequest<UpdateTripStatusRequest> request
    ) {
        return BaseResponse.ok(driverService.updateTripStatus(
                CompanyAuthorization.requireUser(authentication), tripId, request.getWsRequest()));
    }

    @PatchMapping("/driver-trips/{tripId}/passengers/{ticketId}/status")
    public BaseResponse<TicketResponse> updatePassengerStatus(
            Authentication authentication,
            @PathVariable UUID tripId,
            @PathVariable UUID ticketId,
            @Valid @RequestBody BaseRequest<UpdatePassengerStatusRequest> request
    ) {
        return BaseResponse.ok(driverService.updatePassengerStatus(
                CompanyAuthorization.requireUser(authentication), tripId, ticketId, request.getWsRequest()));
    }

    @PostMapping("/driver-trips/{tripId}/passengers/{ticketId}/collect-payment")
    public BaseResponse<TicketResponse> collectPayment(
            Authentication authentication,
            @PathVariable UUID tripId,
            @PathVariable UUID ticketId,
            @Valid @RequestBody BaseRequest<CollectPaymentRequest> request
    ) {
        return BaseResponse.ok(driverService.collectPayment(
                CompanyAuthorization.requireUser(authentication), tripId, ticketId, request.getWsRequest()));
    }

    @PostMapping("/driver-trips/{tripId}/incidents")
    public BaseResponse<DriverTripResponse.IncidentItem> reportIncident(
            Authentication authentication,
            @PathVariable UUID tripId,
            @Valid @RequestBody BaseRequest<CreateIncidentRequest> request
    ) {
        return BaseResponse.ok(driverService.reportIncident(
                CompanyAuthorization.requireUser(authentication), tripId, request.getWsRequest()));
    }

    @GetMapping("/driver-vehicle")
    public BaseResponse<DriverVehicleOverviewResponse> getMyVehicle(Authentication authentication) {
        return BaseResponse.ok(driverService.getMyDriverVehicle(CompanyAuthorization.requireUser(authentication)));
    }
}
