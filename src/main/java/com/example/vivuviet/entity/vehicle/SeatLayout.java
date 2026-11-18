package com.example.vivuviet.entity.vehicle;

import com.example.vivuviet.entity.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
        name = "seat_layouts",
        uniqueConstraints = @UniqueConstraint(name = "uk_seat_layouts_vehicle", columnNames = "vehicle_id")
)
@Getter
@Setter
@NoArgsConstructor
public class SeatLayout extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vehicle_id", nullable = false)
    private Vehicle vehicle;

    @Column(name = "name", nullable = false, length = 120)
    private String name;
}
