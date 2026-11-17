package com.example.vivuviet.dto.request.vehicle;

import com.example.vivuviet.util.Enums.VehicleStatus;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
public class UpdateVehicleRequest {

    @Size(max = 20)
    private String plateNumber;

    @Size(max = 120)
    private String vehicleModel;

    @Min(value = 1, message = "Sức chứa phải lớn hơn 0")
    private Integer passengerCapacity;

    @Size(max = 120)
    private String vehicleType;

    private Integer manufacturingYear;

    @Size(max = 80)
    private String fuelType;

    @Size(max = 80)
    private String color;

    private VehicleStatus status;

    private LocalDate inspectionExpiresOn;
}
