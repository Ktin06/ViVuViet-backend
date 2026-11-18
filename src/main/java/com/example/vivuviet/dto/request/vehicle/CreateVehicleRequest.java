package com.example.vivuviet.dto.request.vehicle;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
public class CreateVehicleRequest {

    @NotBlank(message = "Biển số xe không được để trống")
    @Size(max = 20)
    private String plateNumber;

    @NotBlank(message = "Dòng xe không được để trống")
    @Size(max = 120)
    private String vehicleModel;

    @NotNull(message = "Sức chứa không được để trống")
    @Min(value = 1, message = "Sức chứa phải lớn hơn 0")
    private Integer passengerCapacity;

    @Size(max = 120)
    private String vehicleType;

    private Integer manufacturingYear;

    @Size(max = 80)
    private String fuelType;

    @Size(max = 80)
    private String color;

    private LocalDate inspectionExpiresOn;
}
