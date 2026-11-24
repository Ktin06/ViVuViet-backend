package com.example.vivuviet.dto.response.dashboard;

import com.example.vivuviet.util.Enums.IncidentStatus;
import com.example.vivuviet.util.Enums.IncidentType;
import com.example.vivuviet.util.Enums.TripStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DashboardOverviewResponse {

    private Summary summary;
    private List<TripPoint> tripPoints;
    private List<TodayTrip> todayTrips;
    private List<TopDriver> topDrivers;
    private List<TopRoute> topRoutes;
    private List<OpenIncident> openIncidents;
    private AccountStats accountStats;

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Summary {
        private long totalTrips;
        private long draft;
        private long scheduled;
        private long inProgress;
        private long completed;
        private long cancelled;
        private long confirmedTickets;
        private long confirmedTicketValue;
        private long actualCollected;
        private long previousTotalTrips;
        private long previousConfirmedTickets;
        private long previousConfirmedTicketValue;
        private Double tripsChangePct;
        private Double ticketsChangePct;
        private Double ticketValueChangePct;
        private String currency;
        private String ticketValueNote;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TripPoint {
        private LocalDate date;
        private long totalTrips;
        private long revenue;
        private long ticketCount;
        private Map<TripStatus, Long> byStatus;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TodayTrip {
        private UUID tripId;
        private String tripCode;
        private String routeName;
        private String originAreaName;
        private String destinationAreaName;
        private OffsetDateTime departureAt;
        private OffsetDateTime actualDepartureAt;
        private TripStatus tripStatus;
        private UUID vehicleId;
        private String vehiclePlate;
        private UUID driverId;
        private String driverName;
        private String assignmentStatus;
        private long lateMinutes;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TopDriver {
        private UUID driverId;
        private String driverName;
        private long assignedTrips;
        private long completedTrips;
        private long inProgressTrips;
        private long scheduledTrips;
        private long cancelledTrips;
        private long revenue;
        private Double rating;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TopRoute {
        private UUID routeId;
        private String routeCode;
        private String routeName;
        private long tripCount;
        private long passengerCount;
        private long revenue;
        private long seatCount;
        private Long occupancyRate;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OpenIncident {
        private UUID incidentId;
        private String incidentCode;
        private UUID tripId;
        private String tripCode;
        private IncidentType type;
        private String typeLabel;
        private String description;
        private UUID driverId;
        private String driverName;
        private OffsetDateTime reportedAt;
        private long ageMinutes;
        private IncidentStatus status;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AccountStats {
        private long totalAdmins;
        private long activeAdmins;
        private long suspendedAdmins;
        private long totalDrivers;
        private long activeDrivers;
        private long lockedDrivers;
        private long totalCustomers;
        private long newCustomersInRange;
    }
}
