package com.example.vivuviet.dto.response.trip;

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
public class TripFormOptionsResponse {

    private List<RouteOption> routes;
    private List<VehicleOption> vehicles;
    private List<DriverOption> drivers;

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RouteOption {
        private UUID id;
        private String code;
        private String name;
        private Integer durationMinutes;
        private Long baseFareAmount;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class VehicleOption {
        private UUID id;
        private String plateNumber;
        private String vehicleModel;
        private Integer passengerCapacity;
        private boolean hasSeatLayout;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DriverOption {
        private UUID driverId;
        private String fullName;
        private String licenseClass;
    }
}
