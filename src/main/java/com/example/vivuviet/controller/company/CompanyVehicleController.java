package com.example.vivuviet.controller.company;

import com.example.vivuviet.dto.request.BaseRequest;
import com.example.vivuviet.dto.request.vehicle.ConfigureVehicleSeatsRequest;
import com.example.vivuviet.dto.request.vehicle.CreateVehicleRequest;
import com.example.vivuviet.dto.request.vehicle.UpdateVehicleRequest;
import com.example.vivuviet.dto.request.vehicle.VehicleDocumentRequest;
import com.example.vivuviet.dto.response.BaseResponse;
import com.example.vivuviet.dto.response.vehicle.VehicleDetailResponse;
import com.example.vivuviet.dto.response.vehicle.VehicleDocumentResponse;
import com.example.vivuviet.dto.response.vehicle.VehicleListResponse;
import com.example.vivuviet.dto.response.vehicle.VehicleResponse;
import com.example.vivuviet.dto.response.vehicle.VehicleSeatLayoutResponse;
import com.example.vivuviet.service.vehicle.VehicleService;
import com.example.vivuviet.util.Enums.VehicleDocumentType;
import com.example.vivuviet.util.Enums.VehicleStatus;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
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

import java.util.UUID;

@RestController
@RequestMapping("/bus-companies/{companyId}/vehicles")
@RequiredArgsConstructor
public class CompanyVehicleController {

    private final VehicleService vehicleService;

    @GetMapping
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<VehicleListResponse> listVehicles(
            @PathVariable UUID companyId,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) VehicleStatus status
    ) {
        return BaseResponse.ok(vehicleService.listVehicles(companyId, q, status));
    }

    @GetMapping("/{vehicleId}")
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<VehicleDetailResponse> getVehicleDetail(
            @PathVariable UUID companyId,
            @PathVariable UUID vehicleId
    ) {
        return BaseResponse.ok(vehicleService.getVehicleDetail(companyId, vehicleId));
    }

    @PostMapping
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<VehicleResponse> createVehicle(
            @PathVariable UUID companyId,
            @Valid @RequestBody BaseRequest<CreateVehicleRequest> request
    ) {
        return BaseResponse.ok(vehicleService.createVehicle(companyId, request.getWsRequest()));
    }

    @PatchMapping("/{vehicleId}")
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<VehicleResponse> updateVehicle(
            @PathVariable UUID companyId,
            @PathVariable UUID vehicleId,
            @Valid @RequestBody BaseRequest<UpdateVehicleRequest> request
    ) {
        return BaseResponse.ok(vehicleService.updateVehicle(companyId, vehicleId, request.getWsRequest()));
    }

    @DeleteMapping("/{vehicleId}")
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<Void> deleteVehicle(
            @PathVariable UUID companyId,
            @PathVariable UUID vehicleId
    ) {
        vehicleService.deleteVehicle(companyId, vehicleId);
        return BaseResponse.ok();
    }

    @PutMapping("/{vehicleId}/seats")
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<VehicleSeatLayoutResponse> configureSeats(
            @PathVariable UUID companyId,
            @PathVariable UUID vehicleId,
            @Valid @RequestBody BaseRequest<ConfigureVehicleSeatsRequest> request
    ) {
        return BaseResponse.ok(vehicleService.configureSeats(companyId, vehicleId, request.getWsRequest()));
    }

    @PutMapping("/{vehicleId}/documents/{documentType}")
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<VehicleDocumentResponse> upsertDocument(
            @PathVariable UUID companyId,
            @PathVariable UUID vehicleId,
            @PathVariable VehicleDocumentType documentType,
            @Valid @RequestBody BaseRequest<VehicleDocumentRequest> request
    ) {
        return BaseResponse.ok(vehicleService.upsertDocument(companyId, vehicleId, documentType, request.getWsRequest()));
    }
}
