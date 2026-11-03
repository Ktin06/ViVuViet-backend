package com.example.vivuviet.dto.request.route;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
public class CreateRouteRequest {

    @NotBlank(message = "Mã tuyến không được để trống")
    @Size(max = 50)
    private String code;

    @NotBlank(message = "Tên tuyến không được để trống")
    @Size(max = 200)
    private String name;

    @NotNull(message = "Điểm đi không được để trống")
    private UUID originAreaId;

    @NotNull(message = "Điểm đến không được để trống")
    private UUID destinationAreaId;

    @DecimalMin(value = "0.01", message = "Quãng đường phải lớn hơn 0")
    private BigDecimal distanceKm;

    @Positive(message = "Thời lượng phải lớn hơn 0")
    private Integer durationMinutes;

    @NotNull(message = "Giá vé cơ bản không được để trống")
    @Positive(message = "Giá vé cơ bản phải lớn hơn 0")
    private Long baseFareAmount;
}
