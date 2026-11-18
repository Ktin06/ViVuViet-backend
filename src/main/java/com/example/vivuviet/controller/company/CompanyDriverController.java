package com.example.vivuviet.controller.company;

import com.example.vivuviet.dto.request.BaseRequest;
import com.example.vivuviet.dto.request.driver.CreateCompanyDriverRequest;
import com.example.vivuviet.dto.request.driver.ResetCompanyDriverPasswordRequest;
import com.example.vivuviet.dto.request.driver.UpdateCompanyDriverRequest;
import com.example.vivuviet.dto.request.driver.UpdateCompanyDriverStatusRequest;
import com.example.vivuviet.dto.response.BaseResponse;
import com.example.vivuviet.dto.response.PageResponse;
import com.example.vivuviet.dto.response.driver.CompanyDriverCredentialResponse;
import com.example.vivuviet.dto.response.driver.CompanyDriverDetailResponse;
import com.example.vivuviet.dto.response.driver.CompanyDriverResponse;
import com.example.vivuviet.service.driver.CompanyDriverService;
import com.example.vivuviet.util.Enums.CompanyDriverStatus;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/bus-companies/{companyId}/drivers")
@RequiredArgsConstructor
public class CompanyDriverController {

    private final CompanyDriverService companyDriverService;

    @GetMapping
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<PageResponse<CompanyDriverResponse>> listDrivers(
            @PathVariable UUID companyId,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) CompanyDriverStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return BaseResponse.ok(companyDriverService.listDrivers(companyId, search, status, page, size));
    }

    @GetMapping("/{driverId}")
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<CompanyDriverDetailResponse> getDriverDetail(
            @PathVariable UUID companyId,
            @PathVariable UUID driverId
    ) {
        return BaseResponse.ok(companyDriverService.getDriverDetail(companyId, driverId));
    }

    @PostMapping
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<CompanyDriverCredentialResponse> createDriver(
            @PathVariable UUID companyId,
            @Valid @RequestBody BaseRequest<CreateCompanyDriverRequest> request
    ) {
        return BaseResponse.ok(companyDriverService.createDriver(companyId, request.getWsRequest()));
    }

    @PatchMapping("/{driverId}")
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<CompanyDriverResponse> updateDriver(
            @PathVariable UUID companyId,
            @PathVariable UUID driverId,
            @Valid @RequestBody BaseRequest<UpdateCompanyDriverRequest> request
    ) {
        return BaseResponse.ok(companyDriverService.updateDriver(companyId, driverId, request.getWsRequest()));
    }

    @PatchMapping("/{driverId}/status")
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<CompanyDriverResponse> updateDriverStatus(
            @PathVariable UUID companyId,
            @PathVariable UUID driverId,
            @Valid @RequestBody BaseRequest<UpdateCompanyDriverStatusRequest> request
    ) {
        return BaseResponse.ok(companyDriverService.updateDriverStatus(companyId, driverId, request.getWsRequest()));
    }

    @PostMapping("/{driverId}/reset-password")
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<CompanyDriverCredentialResponse> resetPassword(
            @PathVariable UUID companyId,
            @PathVariable UUID driverId,
            @RequestBody(required = false) BaseRequest<ResetCompanyDriverPasswordRequest> request
    ) {
        ResetCompanyDriverPasswordRequest payload = request != null ? request.getWsRequest() : null;
        return BaseResponse.ok(companyDriverService.resetPassword(companyId, driverId, payload));
    }
}
