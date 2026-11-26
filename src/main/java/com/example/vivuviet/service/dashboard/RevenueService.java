package com.example.vivuviet.service.dashboard;

import com.example.vivuviet.dto.response.dashboard.RevenueOverviewResponse;
import com.example.vivuviet.util.Enums.TicketStatus;

import java.time.LocalDate;
import java.util.UUID;

public interface RevenueService {

    RevenueOverviewResponse getRevenueOverview(
            UUID companyId, LocalDate from, LocalDate to, TicketStatus status, UUID routeId);
}
