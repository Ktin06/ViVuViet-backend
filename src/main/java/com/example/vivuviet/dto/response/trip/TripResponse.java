package com.example.vivuviet.dto.response.trip;

import com.example.vivuviet.util.Enums.TripSalesStatus;
import com.example.vivuviet.util.Enums.TripStatus;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TripResponse {

    private UUID id;
    private UUID companyId;
    private String companyName;
    private UUID routeId;
    private String routeCode;
    private String routeName;
    private UUID originAreaId;
    private String originAreaName;
    private UUID destinationAreaId;
    private String destinationAreaName;
    private String tripCode;
    private OffsetDateTime departureAt;
    private OffsetDateTime expectedArrivalAt;
    private OffsetDateTime actualDepartureAt;
    private OffsetDateTime actualArrivalAt;
    private OffsetDateTime bookingCutoffAt;
    private Long baseFareAmount;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long driverWage;
    private String currency;
    private TripStatus status;
    private TripSalesStatus salesStatus;
    private OffsetDateTime cancelledAt;
    private String cancellationReason;
    private String cancellationDescription;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;

    // Embedded summaries (eliminates N+1 HTTP calls on admin & public screens)
    private AssignmentSummary assignment;
    private SeatSummary seatSummary;
    private TripIncidentResponse activeIncident;
    private Integer totalSeats;
    private Integer availableSeats;
    private List<TripSeatResponse> seats;

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AssignmentSummary {
        private UUID vehicleId;
        private String plateNumber;
        private String vehicleModel;
        private Integer passengerCapacity;
        private UUID driverId;
        private String driverName;
        private String driverPhone;
        private String assignmentStatus;
        private OffsetDateTime assignedAt;
        private OffsetDateTime acceptedAt;
        private String rejectionReason;
        private UUID assignedBy;
        private String assignedByName;
        private boolean active;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SeatSummary {
        private int totalSeats;
        private int confirmedSeats;
        private int heldSeats;
        private int occupiedSeats;
        private int bookedSeats;
        private int availableSeats;
        private double occupancyRate;
    }
}
