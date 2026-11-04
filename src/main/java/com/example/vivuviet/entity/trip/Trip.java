package com.example.vivuviet.entity.trip;

import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.common.BaseEntity;
import com.example.vivuviet.entity.route.Route;
import com.example.vivuviet.util.Enums.TripSalesStatus;
import com.example.vivuviet.util.Enums.TripStatus;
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

import java.time.OffsetDateTime;

@Entity
@Table(
        name = "trips",
        uniqueConstraints = @UniqueConstraint(name = "uk_trips_route_trip_code", columnNames = {"route_id", "trip_code"}),
        indexes = {
                @Index(name = "ix_trips_route_departure", columnList = "route_id, departure_at"),
                @Index(name = "ix_trips_sales_departure", columnList = "sales_status, status, departure_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
public class Trip extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "route_id", nullable = false)
    private Route route;

    @Column(name = "trip_code", nullable = false, length = 40)
    private String tripCode;

    @Column(name = "fare_amount", nullable = false)
    private Long fareAmount;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency = "VND";

    @Column(name = "departure_at", nullable = false)
    private OffsetDateTime departureAt;

    @Column(name = "expected_arrival_at", nullable = false)
    private OffsetDateTime expectedArrivalAt;

    @Column(name = "booking_cutoff_at", nullable = false)
    private OffsetDateTime bookingCutoffAt;

    @Column(name = "actual_departure_at")
    private OffsetDateTime actualDepartureAt;

    @Column(name = "actual_arrival_at")
    private OffsetDateTime actualArrivalAt;

    @Column(name = "driver_wage", nullable = false)
    private Long driverWage = 0L;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private TripStatus status = TripStatus.DRAFT;

    @Enumerated(EnumType.STRING)
    @Column(name = "sales_status", nullable = false, length = 20)
    private TripSalesStatus salesStatus = TripSalesStatus.CLOSED;

    @Column(name = "cancelled_at")
    private OffsetDateTime cancelledAt;

    @Column(name = "cancellation_reason", length = 500)
    private String cancellationReason;

    @Column(name = "cancellation_description", length = 2000)
    private String cancellationDescription;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private UserAccount createdBy;
}
