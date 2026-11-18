package com.example.vivuviet.dto.request.trip;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
public class AssignTripRequest {

    @NotNull(message = "Xe phân công không được để trống")
    private UUID vehicleId;

    @NotNull(message = "Tài xế phân công không được để trống")
    private UUID driverId;
}
