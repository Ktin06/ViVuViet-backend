package com.example.vivuviet.dto.response.route;

import com.example.vivuviet.util.Enums.RouteStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RouteResponse {

    private UUID id;
    private UUID companyId;
    private String code;
    private String name;
    private UUID originAreaId;
    private String originAreaCode;
    private String originAreaName;
    private UUID destinationAreaId;
    private String destinationAreaCode;
    private String destinationAreaName;
    private BigDecimal distanceKm;
    private Integer durationMinutes;
    private Long baseFareAmount;
    private long tripCount;
    private RouteStatus status;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
