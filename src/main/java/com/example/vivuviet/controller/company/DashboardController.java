package com.example.vivuviet.controller.company;

import com.example.vivuviet.dto.response.BaseResponse;
import com.example.vivuviet.dto.response.dashboard.DashboardOverviewResponse;
import com.example.vivuviet.service.dashboard.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/bus-companies/{companyId}/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping("/overview")
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<DashboardOverviewResponse> getOverview(
            @PathVariable UUID companyId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "5") int topLimit
    ) {
        return BaseResponse.ok(dashboardService.getOverview(companyId, from, to, topLimit));
    }
}
