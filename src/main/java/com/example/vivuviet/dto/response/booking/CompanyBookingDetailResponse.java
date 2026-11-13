package com.example.vivuviet.dto.response.booking;

import com.example.vivuviet.dto.response.trip.TripDetailResponse;
import com.example.vivuviet.dto.response.trip.TripResponse;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyBookingDetailResponse {

    private BookingResponse booking;
    private TripResponse.AssignmentSummary assignment;
    private List<TripDetailResponse.HistoryItem> history;
}
