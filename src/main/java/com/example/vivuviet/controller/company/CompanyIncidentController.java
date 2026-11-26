package com.example.vivuviet.controller.company;

import com.example.vivuviet.dto.request.BaseRequest;
import com.example.vivuviet.dto.request.trip.ResolveIncidentRequest;
import com.example.vivuviet.dto.request.trip.StartIncidentHandlingRequest;
import com.example.vivuviet.dto.response.BaseResponse;
import com.example.vivuviet.dto.response.trip.TripIncidentResponse;
import com.example.vivuviet.security.CompanyAuthorization;
import com.example.vivuviet.service.trip.CompanyIncidentService;
import com.example.vivuviet.util.Enums.IncidentStatus;
import com.example.vivuviet.util.Enums.IncidentType;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/bus-companies/{companyId}")
@RequiredArgsConstructor
public class CompanyIncidentController {

    private final CompanyIncidentService companyIncidentService;

    @GetMapping("/incidents")
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<List<TripIncidentResponse>> listIncidents(
            @PathVariable UUID companyId,
            @RequestParam(required = false) IncidentStatus status,
            @RequestParam(required = false) UUID tripId,
            @RequestParam(required = false) IncidentType type
    ) {
        return BaseResponse.ok(companyIncidentService.listIncidents(companyId, status, tripId, type));
    }

    @PatchMapping("/trips/{tripId}/incidents/{incidentId}/start")
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<TripIncidentResponse> startHandling(
            @PathVariable UUID companyId,
            @PathVariable UUID tripId,
            @PathVariable UUID incidentId,
            @Valid @RequestBody BaseRequest<StartIncidentHandlingRequest> request,
            Authentication authentication
    ) {
        return BaseResponse.ok(companyIncidentService.startHandling(
                companyId, tripId, incidentId, request.getWsRequest(), CompanyAuthorization.requireUser(authentication)));
    }

    @PatchMapping("/trips/{tripId}/incidents/{incidentId}/resolve")
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<TripIncidentResponse> resolveIncident(
            @PathVariable UUID companyId,
            @PathVariable UUID tripId,
            @PathVariable UUID incidentId,
            @Valid @RequestBody BaseRequest<ResolveIncidentRequest> request,
            Authentication authentication
    ) {
        return BaseResponse.ok(companyIncidentService.resolveIncident(
                companyId, tripId, incidentId, request.getWsRequest(), CompanyAuthorization.requireUser(authentication)));
    }
}
