package com.example.vivuviet.entity.route;

import com.example.vivuviet.entity.common.BaseEntity;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.util.Enums.RouteStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(
        name = "routes",
        uniqueConstraints = @UniqueConstraint(name = "uk_routes_company_code", columnNames = {"company_id", "code"}),
        indexes = {
                @Index(name = "ix_routes_company_status", columnList = "company_id, status"),
                @Index(name = "ix_routes_company_origin_destination", columnList = "company_id, origin_area_id, destination_area_id"),
                @Index(name = "ix_routes_origin_destination", columnList = "origin_area_id, destination_area_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
public class Route extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private BusCompany company;

    @Column(name = "code", nullable = false, length = 50)
    private String code;

    @Column(name = "name", nullable = false, length = 200)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "origin_area_id", nullable = false)
    private Area originArea;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "destination_area_id", nullable = false)
    private Area destinationArea;

    @Column(name = "distance_km", precision = 8, scale = 2)
    private BigDecimal distanceKm;

    @Column(name = "duration_minutes")
    private Integer durationMinutes;

    @Column(name = "base_fare_amount", nullable = false)
    private Long baseFareAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private RouteStatus status = RouteStatus.ACTIVE;
}
