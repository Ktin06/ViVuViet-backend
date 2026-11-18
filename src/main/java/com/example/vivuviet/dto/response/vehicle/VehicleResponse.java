package com.example.vivuviet.dto.response.vehicle;

import com.example.vivuviet.util.Enums.VehicleStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VehicleResponse {

    private UUID id;
    private UUID companyId;
    private String plateNumber;
    private String vehicleModel;
    private Integer passengerCapacity;
    private String vehicleType;
    private Integer manufacturingYear;
    private String fuelType;
    private String color;
    private VehicleStatus status;
    private LocalDate inspectionExpiresOn;
    private boolean hasSeatLayout;
    private long configuredSeatCount;
    private OffsetDateTime createdAt;
}
