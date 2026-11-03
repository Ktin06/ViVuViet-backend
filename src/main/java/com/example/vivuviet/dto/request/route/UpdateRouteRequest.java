package com.example.vivuviet.dto.request.route;

import com.example.vivuviet.util.Enums.RouteStatus;
import jakarta.validation.constraints.DecimalMin;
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
public class UpdateRouteRequest {

    @Size(max = 50)
    private String code;

    @Size(max = 200)
    private String name;

    private UUID originAreaId;
    private UUID destinationAreaId;

    @DecimalMin(value = "0.01", message = "Quãng đường phải lớn hơn 0")
    private BigDecimal distanceKm;

    @Positive(message = "Thời lượng phải lớn hơn 0")
    private Integer durationMinutes;

    @Positive(message = "Giá vé cơ bản phải lớn hơn 0")
    private Long baseFareAmount;

    private RouteStatus status;
}
