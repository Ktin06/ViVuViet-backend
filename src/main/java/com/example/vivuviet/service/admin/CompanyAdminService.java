package com.example.vivuviet.service.admin;

import com.example.vivuviet.dto.request.admin.CreateCompanyAdminRequest;
import com.example.vivuviet.dto.request.admin.ResetCompanyAdminPasswordRequest;
import com.example.vivuviet.dto.request.admin.UpdateCompanyAdminRequest;
import com.example.vivuviet.dto.request.admin.UpdateCompanyAdminStatusRequest;
import com.example.vivuviet.dto.response.admin.CompanyAdminCredentialResponse;
import com.example.vivuviet.dto.response.admin.CompanyAdminListResponse;
import com.example.vivuviet.dto.response.admin.CompanyAdminResponse;
import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.util.Enums.CompanyMemberStatus;

import java.util.UUID;

public interface CompanyAdminService {

    CompanyAdminListResponse listAdmins(UUID companyId, String q, CompanyMemberStatus status, int page, int size);

    CompanyAdminResponse getAdmin(UUID companyId, UUID adminUserId);

    CompanyAdminCredentialResponse createAdmin(UUID companyId, CreateCompanyAdminRequest request);

    CompanyAdminResponse updateAdmin(UUID companyId, UUID adminUserId, UpdateCompanyAdminRequest request);

    CompanyAdminResponse updateAdminStatus(
            UUID companyId, UUID adminUserId, UpdateCompanyAdminStatusRequest request, UserAccount actor);

    CompanyAdminCredentialResponse resetPassword(
            UUID companyId, UUID adminUserId, ResetCompanyAdminPasswordRequest request);
}
