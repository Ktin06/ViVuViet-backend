package com.example.vivuviet.controller.company;

import com.example.vivuviet.dto.response.BaseResponse;
import com.example.vivuviet.dto.response.dashboard.RevenueOverviewResponse;
import com.example.vivuviet.service.dashboard.RevenueService;
import com.example.vivuviet.util.Enums.TicketStatus;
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
@RequestMapping("/bus-companies/{companyId}/reports/revenue")
@RequiredArgsConstructor
public class RevenueController {

    private final RevenueService revenueService;

    @GetMapping("/overview")
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<RevenueOverviewResponse> getRevenueOverview(
            @PathVariable UUID companyId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) TicketStatus status,
            @RequestParam(required = false) UUID routeId
    ) {
        return BaseResponse.ok(revenueService.getRevenueOverview(companyId, from, to, status, routeId));
    }
}
