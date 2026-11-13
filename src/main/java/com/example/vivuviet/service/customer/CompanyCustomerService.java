package com.example.vivuviet.service.customer;

import com.example.vivuviet.dto.response.customer.CompanyCustomerDetailResponse;
import com.example.vivuviet.dto.response.customer.CompanyCustomerResponse;

import java.util.List;
import java.util.UUID;

public interface CompanyCustomerService {

    List<CompanyCustomerResponse> listCustomers(UUID companyId, String q);

    CompanyCustomerDetailResponse getCustomerDetail(UUID companyId, UUID customerId);
}
