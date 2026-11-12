package com.example.vivuviet.entity.booking;

import com.example.vivuviet.entity.common.BaseEntity;
import com.example.vivuviet.util.Enums.PassengerTripStatus;
import com.example.vivuviet.util.Enums.TicketStatus;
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
        name = "tickets",
        uniqueConstraints = @UniqueConstraint(name = "uk_tickets_code", columnNames = "ticket_code"),
        indexes = {
                @Index(name = "ix_tickets_booking", columnList = "booking_id"),
                @Index(name = "ix_tickets_seat", columnList = "trip_seat_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
public class Ticket extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "booking_id", nullable = false)
    private Booking booking;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trip_seat_id", nullable = false)
    private TripSeat tripSeat;

    @Column(name = "ticket_code", nullable = false, length = 24)
    private String ticketCode;

    @Column(name = "passenger_name", nullable = false, length = 120)
    private String passengerName;

    @Column(name = "passenger_phone", length = 30)
    private String passengerPhone;

    @Column(name = "pickup_address", nullable = false, length = 500)
    private String pickupAddress;

    @Column(name = "dropoff_address", nullable = false, length = 500)
    private String dropoffAddress;

    @Column(name = "fare_amount", nullable = false)
    private Long fareAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private TicketStatus status = TicketStatus.HOLDING;

    @Enumerated(EnumType.STRING)
    @Column(name = "passenger_trip_status", nullable = false, length = 20)
    private PassengerTripStatus passengerTripStatus = PassengerTripStatus.WAITING_PICKUP;

    @Column(name = "boarded_at")
    private OffsetDateTime boardedAt;

    @Column(name = "completed_at")
    private OffsetDateTime completedAt;
}
