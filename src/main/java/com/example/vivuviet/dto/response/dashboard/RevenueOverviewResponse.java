package com.example.vivuviet.dto.response.dashboard;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RevenueOverviewResponse {

    private ReportBlock report;
    private List<RouteRevenueItem> byRoute;
    private ReconciliationBlock reconciliation;

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ReportBlock {
        private LocalDate from;
        private LocalDate to;
        private String currency;
        private long totalRevenue;
        private long totalTickets;
        private long previousRevenue;
        private long previousTickets;
        private Double revenueChangePct;
        private Double ticketsChangePct;
        private List<PeriodItem> periods;
        private AnalyticsBlock analytics;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PeriodItem {
        private LocalDate date;
        private long revenue;
        private long tickets;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AnalyticsBlock {
        private long collectedRevenue;
        private long previousCollectedRevenue;
        private Double collectedRevenueChangePct;
        private long bookedTickets;
        private long collectedTickets;
        private long cancelledCollectedRevenue;
        private long cancelledCollectedTickets;
        private Double collectionRate;
        private long cancelledTickets;
        private List<DailyCollectionItem> daily;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DailyCollectionItem {
        private LocalDate date;
        private long expectedRevenue;
        private long collectedRevenue;
        private long bookedTickets;
        private long collectedTickets;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RouteRevenueItem {
        private UUID routeId;
        private String routeCode;
        private String routeName;
        private long collectedRevenue;
        private long expectedRevenue;
        private long collectedTickets;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ReconciliationBlock {
        private long mismatchedTrips;
        private Totals totals;
        private List<TripReconciliationItem> trips;

        @Getter
        @Setter
        @Builder
        @NoArgsConstructor
        @AllArgsConstructor
        public static class Totals {
            private long bookedTickets;
            private long collectedTickets;
            private long expectedRevenue;
            private long collectedRevenue;
            private long driverWages;
            private long difference;
        }

        @Getter
        @Setter
        @Builder
        @NoArgsConstructor
        @AllArgsConstructor
        public static class TripReconciliationItem {
            private UUID tripId;
            private String tripCode;
            private UUID routeId;
            private String routeName;
            private OffsetDateTime departureAt;
            private long bookedTickets;
            private long collectedTickets;
            private long expectedRevenue;
            private long collectedRevenue;
            private long driverWage;
            private long difference;
        }
    }
}
