package com.example.vivuviet.dto.response.driver;

import com.example.vivuviet.util.Enums.TripStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyDriverDetailResponse {

    private CompanyDriverResponse driver;
    private List<RecentTripItem> recentTrips;

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RecentTripItem {
        private UUID tripId;
        private String tripCode;
        private String routeName;
        private OffsetDateTime departureAt;
        private OffsetDateTime expectedArrivalAt;
        private TripStatus tripStatus;
        private String assignmentStatus;
    }
}
