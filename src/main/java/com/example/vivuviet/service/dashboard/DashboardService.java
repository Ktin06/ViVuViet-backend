package com.example.vivuviet.service.dashboard;

import com.example.vivuviet.dto.response.dashboard.DashboardOverviewResponse;

import java.time.LocalDate;
import java.util.UUID;

public interface DashboardService {

    DashboardOverviewResponse getOverview(UUID companyId, LocalDate from, LocalDate to, int topLimit);
}
