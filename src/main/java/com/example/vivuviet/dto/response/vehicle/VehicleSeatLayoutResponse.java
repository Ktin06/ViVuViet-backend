package com.example.vivuviet.dto.response.vehicle;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;
import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VehicleSeatLayoutResponse {

    private UUID id;
    private UUID vehicleId;
    private String name;
    private int totalSeats;
    private List<SeatItem> seats;

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SeatItem {
        private UUID id;
        private String seatCode;
        private Integer rowNo;
        private Integer columnNo;
    }
}
