package com.example.vivuviet.controller.company;

import com.example.vivuviet.dto.request.BaseRequest;
import com.example.vivuviet.dto.request.admin.CreateCompanyAdminRequest;
import com.example.vivuviet.dto.request.admin.ResetCompanyAdminPasswordRequest;
import com.example.vivuviet.dto.request.admin.UpdateCompanyAdminRequest;
import com.example.vivuviet.dto.request.admin.UpdateCompanyAdminStatusRequest;
import com.example.vivuviet.dto.response.BaseResponse;
import com.example.vivuviet.dto.response.admin.CompanyAdminCredentialResponse;
import com.example.vivuviet.dto.response.admin.CompanyAdminListResponse;
import com.example.vivuviet.dto.response.admin.CompanyAdminResponse;
import com.example.vivuviet.security.CompanyAuthorization;
import com.example.vivuviet.service.admin.CompanyAdminService;
import com.example.vivuviet.util.Enums.CompanyMemberStatus;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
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
@RequestMapping("/bus-companies/{companyId}/admins")
@RequiredArgsConstructor
public class CompanyAdminController {

    private final CompanyAdminService companyAdminService;

    @GetMapping
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<CompanyAdminListResponse> listAdmins(
            @PathVariable UUID companyId,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) CompanyMemberStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        return BaseResponse.ok(companyAdminService.listAdmins(companyId, q, status, page, size));
    }

    @GetMapping("/{adminId}")
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<CompanyAdminResponse> getAdmin(
            @PathVariable UUID companyId,
            @PathVariable UUID adminId
    ) {
        return BaseResponse.ok(companyAdminService.getAdmin(companyId, adminId));
    }

    @PostMapping
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<CompanyAdminCredentialResponse> createAdmin(
            @PathVariable UUID companyId,
            @Valid @RequestBody BaseRequest<CreateCompanyAdminRequest> request
    ) {
        return BaseResponse.ok(companyAdminService.createAdmin(companyId, request.getWsRequest()));
    }

    @PatchMapping("/{adminId}")
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<CompanyAdminResponse> updateAdmin(
            @PathVariable UUID companyId,
            @PathVariable UUID adminId,
            @Valid @RequestBody BaseRequest<UpdateCompanyAdminRequest> request
    ) {
        return BaseResponse.ok(companyAdminService.updateAdmin(companyId, adminId, request.getWsRequest()));
    }

    @PatchMapping("/{adminId}/status")
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<CompanyAdminResponse> updateAdminStatus(
            @PathVariable UUID companyId,
            @PathVariable UUID adminId,
            @Valid @RequestBody BaseRequest<UpdateCompanyAdminStatusRequest> request,
            Authentication authentication
    ) {
        return BaseResponse.ok(companyAdminService.updateAdminStatus(
                companyId, adminId, request.getWsRequest(), CompanyAuthorization.requireUser(authentication)));
    }

    @PostMapping("/{adminId}/reset-password")
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<CompanyAdminCredentialResponse> resetPassword(
            @PathVariable UUID companyId,
            @PathVariable UUID adminId,
            @RequestBody(required = false) BaseRequest<ResetCompanyAdminPasswordRequest> request
    ) {
        ResetCompanyAdminPasswordRequest payload = request != null ? request.getWsRequest() : null;
        return BaseResponse.ok(companyAdminService.resetPassword(companyId, adminId, payload));
    }
}
