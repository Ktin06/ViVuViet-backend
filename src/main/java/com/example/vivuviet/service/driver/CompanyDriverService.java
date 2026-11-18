package com.example.vivuviet.service.driver;

import com.example.vivuviet.dto.request.driver.CreateCompanyDriverRequest;
import com.example.vivuviet.dto.request.driver.ResetCompanyDriverPasswordRequest;
import com.example.vivuviet.dto.request.driver.UpdateCompanyDriverRequest;
import com.example.vivuviet.dto.request.driver.UpdateCompanyDriverStatusRequest;
import com.example.vivuviet.dto.response.PageResponse;
import com.example.vivuviet.dto.response.driver.CompanyDriverCredentialResponse;
import com.example.vivuviet.dto.response.driver.CompanyDriverDetailResponse;
import com.example.vivuviet.dto.response.driver.CompanyDriverResponse;
import com.example.vivuviet.util.Enums.CompanyDriverStatus;

import java.util.UUID;

public interface CompanyDriverService {

    PageResponse<CompanyDriverResponse> listDrivers(
            UUID companyId, String search, CompanyDriverStatus status, int page, int size);

    CompanyDriverDetailResponse getDriverDetail(UUID companyId, UUID driverUserId);

    CompanyDriverCredentialResponse createDriver(UUID companyId, CreateCompanyDriverRequest request);

    CompanyDriverResponse updateDriver(UUID companyId, UUID driverUserId, UpdateCompanyDriverRequest request);

    CompanyDriverResponse updateDriverStatus(UUID companyId, UUID driverUserId, UpdateCompanyDriverStatusRequest request);

    CompanyDriverCredentialResponse resetPassword(UUID companyId, UUID driverUserId, ResetCompanyDriverPasswordRequest request);
}
