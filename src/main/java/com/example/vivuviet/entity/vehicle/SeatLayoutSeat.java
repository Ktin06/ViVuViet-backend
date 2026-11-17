package com.example.vivuviet.entity.vehicle;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "seat_layout_seats",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_layout_seat_code", columnNames = {"seat_layout_id", "seat_code"}),
                @UniqueConstraint(name = "uk_layout_seat_position", columnNames = {"seat_layout_id", "row_no", "column_no"})
        }
)
@Getter
@Setter
@NoArgsConstructor
public class SeatLayoutSeat {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "seat_layout_id", nullable = false)
    private SeatLayout seatLayout;

    @Column(name = "seat_code", nullable = false, length = 20)
    private String seatCode;

    @Column(name = "row_no", nullable = false)
    private Integer rowNo;

    @Column(name = "column_no", nullable = false)
    private Integer columnNo;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;
}
