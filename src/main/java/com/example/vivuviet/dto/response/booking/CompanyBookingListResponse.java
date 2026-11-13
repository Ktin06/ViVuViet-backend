package com.example.vivuviet.dto.response.booking;

import com.example.vivuviet.dto.response.PageResponse;
import com.example.vivuviet.util.Enums.BookingViewStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.Map;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyBookingListResponse {

    private PageResponse<BookingResponse> page;
    private Map<BookingViewStatus, Long> statusCounts;
    private TodayStatistics statistics;

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TodayStatistics {
        private long totalBookingsToday;
        private long confirmedBookingsToday;
        private long cancelledBookingsToday;
        private long totalTicketsToday;
        private long quotedRevenueToday;
        private long collectedRevenueToday;
    }
}
