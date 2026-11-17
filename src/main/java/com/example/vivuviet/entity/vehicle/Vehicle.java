package com.example.vivuviet.entity.vehicle;

import com.example.vivuviet.entity.common.BaseEntity;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.util.Enums.VehicleStatus;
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

@Entity
@Table(
        name = "vehicles",
        uniqueConstraints = @UniqueConstraint(name = "uk_vehicles_company_plate", columnNames = {"company_id", "plate_normalized"}),
        indexes = @Index(name = "ix_vehicles_company_status", columnList = "company_id, status")
)
@Getter
@Setter
@NoArgsConstructor
public class Vehicle extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private BusCompany company;

    @Column(name = "plate_normalized", nullable = false, length = 20)
    private String plateNormalized;

    @Column(name = "vehicle_model", nullable = false, length = 120)
    private String vehicleModel;

    @Column(name = "passenger_capacity", nullable = false)
    private Integer passengerCapacity;

    @Column(name = "vehicle_type", length = 120)
    private String vehicleType;

    @Column(name = "manufacturing_year")
    private Integer manufacturingYear;

    @Column(name = "fuel_type", length = 80)
    private String fuelType;

    @Column(name = "color", length = 80)
    private String color;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private VehicleStatus status = VehicleStatus.ACTIVE;
}
