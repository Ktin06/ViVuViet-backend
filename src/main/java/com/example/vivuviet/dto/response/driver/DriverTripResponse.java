package com.example.vivuviet.dto.response.driver;

import com.example.vivuviet.dto.response.booking.TicketResponse;
import com.example.vivuviet.util.Enums.IncidentStatus;
import com.example.vivuviet.util.Enums.IncidentType;
import com.example.vivuviet.util.Enums.TripStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DriverTripResponse {

    private UUID tripId;
    private String tripCode;
    private UUID companyId;
    private String companyName;
    private UUID routeId;
    private String routeCode;
    private String routeName;
    private String originAreaName;
    private String destinationAreaName;
    private BigDecimal distanceKm;
    private Integer durationMinutes;
    private OffsetDateTime departureAt;
    private OffsetDateTime expectedArrivalAt;
    private OffsetDateTime actualDepartureAt;
    private OffsetDateTime actualArrivalAt;
    private Long baseFareAmount;
    private Long driverWage;
    private String currency;
    private TripStatus tripStatus;
    private String assignmentStatus;
    private OffsetDateTime assignedAt;
    private OffsetDateTime acceptedAt;
    private UUID vehicleId;
    private String vehiclePlate;
    private String vehicleModel;
    private Integer vehicleCapacity;
    private int passengerCount;
    private long expectedRevenue;
    private long collectedRevenue;
    private List<TicketResponse> passengers;
    private List<IncidentItem> incidents;

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class IncidentItem {
        private UUID id;
        private IncidentType type;
        private String description;
        private IncidentStatus status;
        private OffsetDateTime openedAt;
        private OffsetDateTime resolvedAt;
    }
}
