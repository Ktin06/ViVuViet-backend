package com.example.vivuviet.controller.company;

import com.example.vivuviet.dto.response.BaseResponse;
import com.example.vivuviet.dto.response.customer.CompanyCustomerDetailResponse;
import com.example.vivuviet.dto.response.customer.CompanyCustomerResponse;
import com.example.vivuviet.service.customer.CompanyCustomerService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/bus-companies/{companyId}/customers")
@RequiredArgsConstructor
public class CompanyCustomerController {

    private final CompanyCustomerService companyCustomerService;

    @GetMapping
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<List<CompanyCustomerResponse>> listCustomers(
            @PathVariable UUID companyId,
            @RequestParam(required = false) String q
    ) {
        return BaseResponse.ok(companyCustomerService.listCustomers(companyId, q));
    }

    @GetMapping("/{customerId}")
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<CompanyCustomerDetailResponse> getCustomerDetail(
            @PathVariable UUID companyId,
            @PathVariable UUID customerId
    ) {
        return BaseResponse.ok(companyCustomerService.getCustomerDetail(companyId, customerId));
    }
}
