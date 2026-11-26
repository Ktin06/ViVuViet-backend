package com.example.vivuviet.service.dashboard;

import com.example.vivuviet.dto.response.dashboard.DashboardOverviewResponse;
import com.example.vivuviet.entity.booking.Booking;
import com.example.vivuviet.entity.booking.Ticket;
import com.example.vivuviet.entity.booking.TicketCollection;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.entity.company.CompanyMember;
import com.example.vivuviet.entity.company.DriverProfile;
import com.example.vivuviet.entity.route.Route;
import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.entity.trip.TripDriverAssignment;
import com.example.vivuviet.entity.trip.TripIncident;
import com.example.vivuviet.entity.trip.TripVehicleAssignment;
import com.example.vivuviet.exception.ApplicationException;
import com.example.vivuviet.repository.booking.BookingRepository;
import com.example.vivuviet.repository.booking.TicketCollectionRepository;
import com.example.vivuviet.repository.booking.TicketRepository;
import com.example.vivuviet.repository.booking.TripSeatRepository;
import com.example.vivuviet.repository.company.BusCompanyRepository;
import com.example.vivuviet.repository.company.CompanyMemberRepository;
import com.example.vivuviet.repository.company.DriverProfileRepository;
import com.example.vivuviet.repository.trip.TripDriverAssignmentRepository;
import com.example.vivuviet.repository.trip.TripIncidentRepository;
import com.example.vivuviet.repository.trip.TripRepository;
import com.example.vivuviet.repository.trip.TripVehicleAssignmentRepository;
import com.example.vivuviet.util.Enums.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DashboardServiceImpl implements DashboardService {

    private final BusCompanyRepository busCompanyRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final DriverProfileRepository driverProfileRepository;
    private final BookingRepository bookingRepository;
    private final TripRepository tripRepository;
    private final TicketRepository ticketRepository;
    private final TicketCollectionRepository ticketCollectionRepository;
    private final TripSeatRepository tripSeatRepository;
    private final TripVehicleAssignmentRepository vehicleAssignmentRepository;
    private final TripDriverAssignmentRepository driverAssignmentRepository;
    private final TripIncidentRepository tripIncidentRepository;

    @Override
    @Transactional(readOnly = true)
    public DashboardOverviewResponse getOverview(UUID companyId, LocalDate from, LocalDate to, int topLimit) {
        BusCompany company = busCompanyRepository.findById(companyId)
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy nhà xe"));

        ZoneId zoneId = ZoneId.of(company.getTimezone());
        LocalDate today = LocalDate.now(zoneId);
        LocalDate effectiveTo = to != null ? to : today;
        LocalDate effectiveFrom = from != null ? from : effectiveTo.minusDays(6);
        if (effectiveFrom.isAfter(effectiveTo)) {
            throw ApplicationException.badRequest("Ngày bắt đầu không được lớn hơn ngày kết thúc");
        }
        int safeLimit = Math.min(Math.max(1, topLimit), 20);

        long daysSpan = ChronoUnit.DAYS.between(effectiveFrom, effectiveTo) + 1;
        LocalDate prevFrom = effectiveFrom.minusDays(daysSpan);
        LocalDate prevTo = effectiveFrom.minusDays(1);

        OffsetDateTime fromAt = effectiveFrom.atStartOfDay(zoneId).toOffsetDateTime();
        OffsetDateTime toAt = effectiveTo.plusDays(1).atStartOfDay(zoneId).toOffsetDateTime();
        OffsetDateTime prevFromAt = prevFrom.atStartOfDay(zoneId).toOffsetDateTime();
        OffsetDateTime prevToAt = prevTo.plusDays(1).atStartOfDay(zoneId).toOffsetDateTime();
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);

        List<Trip> trips = tripRepository.findCompanyTrips(companyId, null, null, fromAt, toAt);
        List<Trip> prevTrips = tripRepository.findCompanyTrips(companyId, null, null, prevFromAt, prevToAt);

        List<Ticket> tickets = ticketRepository.findAllForCompanyTripsInRange(companyId, fromAt, toAt, null);
        List<Ticket> prevTickets = ticketRepository.findAllForCompanyTripsInRange(companyId, prevFromAt, prevToAt, null);

        List<Ticket> confirmedTickets = tickets.stream().filter(t -> t.getStatus() == TicketStatus.CONFIRMED).toList();
        List<Ticket> prevConfirmedTickets = prevTickets.stream().filter(t -> t.getStatus() == TicketStatus.CONFIRMED).toList();

        long confirmedValue = confirmedTickets.stream().mapToLong(Ticket::getFareAmount).sum();
        long prevConfirmedValue = prevConfirmedTickets.stream().mapToLong(Ticket::getFareAmount).sum();

        long actualCollected = 0L;
        if (!confirmedTickets.isEmpty()) {
            actualCollected = ticketCollectionRepository.findAllByTicketIdInWithCollector(
                            confirmedTickets.stream().map(Ticket::getId).toList())
                    .stream()
                    .mapToLong(TicketCollection::getCollectedAmount)
                    .sum();
        }

        // 1. Summary
        DashboardOverviewResponse.Summary summary = DashboardOverviewResponse.Summary.builder()
                .totalTrips(trips.size())
                .draft(countByStatus(trips, TripStatus.DRAFT))
                .scheduled(countByStatus(trips, TripStatus.SCHEDULED))
                .inProgress(countByStatus(trips, TripStatus.IN_PROGRESS))
                .completed(countByStatus(trips, TripStatus.COMPLETED))
                .cancelled(countByStatus(trips, TripStatus.CANCELLED))
                .confirmedTickets(confirmedTickets.size())
                .confirmedTicketValue(confirmedValue)
                .actualCollected(actualCollected)
                .previousTotalTrips(prevTrips.size())
                .previousConfirmedTickets(prevConfirmedTickets.size())
                .previousConfirmedTicketValue(prevConfirmedValue)
                .tripsChangePct(changePct(trips.size(), prevTrips.size()))
                .ticketsChangePct(changePct(confirmedTickets.size(), prevConfirmedTickets.size()))
                .ticketValueChangePct(changePct(confirmedValue, prevConfirmedValue))
                .currency("VND")
                .ticketValueNote("Tổng giá trị vé đã xác nhận (chưa trừ hủy/lệch thu)")
                .build();

        // 2. TripPoints by date
        Map<LocalDate, List<Trip>> tripsByDate = trips.stream()
                .collect(Collectors.groupingBy(t -> t.getDepartureAt().atZoneSameInstant(zoneId).toLocalDate()));
        Map<LocalDate, List<Ticket>> ticketsByDate = confirmedTickets.stream()
                .collect(Collectors.groupingBy(t -> t.getBooking().getTrip().getDepartureAt().atZoneSameInstant(zoneId).toLocalDate()));

        List<DashboardOverviewResponse.TripPoint> tripPoints = new ArrayList<>();
        for (LocalDate d = effectiveFrom; !d.isAfter(effectiveTo); d = d.plusDays(1)) {
            List<Trip> dayTrips = tripsByDate.getOrDefault(d, List.of());
            List<Ticket> dayTickets = ticketsByDate.getOrDefault(d, List.of());
            Map<TripStatus, Long> byStatus = new EnumMap<>(TripStatus.class);
            for (TripStatus s : TripStatus.values()) {
                byStatus.put(s, countByStatus(dayTrips, s));
            }
            tripPoints.add(DashboardOverviewResponse.TripPoint.builder()
                    .date(d)
                    .totalTrips(dayTrips.size())
                    .ticketCount(dayTickets.size())
                    .revenue(dayTickets.stream().mapToLong(Ticket::getFareAmount).sum())
                    .byStatus(byStatus)
                    .build());
        }

        // 3. Today trips
        OffsetDateTime todayStart = today.atStartOfDay(zoneId).toOffsetDateTime();
        OffsetDateTime todayEnd = today.plusDays(1).atStartOfDay(zoneId).toOffsetDateTime();
        List<Trip> todayTripList = tripRepository.findCompanyTrips(companyId, null, null, todayStart, todayEnd);
        List<UUID> todayIds = todayTripList.stream().map(Trip::getId).toList();
        Map<UUID, TripVehicleAssignment> todayVehicles = loadVehiclesByTrip(todayIds);
        Map<UUID, TripDriverAssignment> todayDrivers = loadDriversByTrip(todayIds);

        List<DashboardOverviewResponse.TodayTrip> todayTrips = todayTripList.stream()
                .sorted(Comparator.comparing(Trip::getDepartureAt))
                .map(t -> {
                    TripVehicleAssignment va = todayVehicles.get(t.getId());
                    TripDriverAssignment da = todayDrivers.get(t.getId());
                    long late = computeLateMinutes(t, now);
                    return DashboardOverviewResponse.TodayTrip.builder()
                            .tripId(t.getId())
                            .tripCode(t.getTripCode())
                            .routeName(t.getRoute().getName())
                            .originAreaName(t.getRoute().getOriginArea().getName())
                            .destinationAreaName(t.getRoute().getDestinationArea().getName())
                            .departureAt(t.getDepartureAt())
                            .actualDepartureAt(t.getActualDepartureAt())
                            .tripStatus(t.getStatus())
                            .vehicleId(va != null ? va.getVehicle().getId() : null)
                            .vehiclePlate(va != null ? va.getVehicle().getPlateNormalized() : null)
                            .driverId(da != null ? da.getDriverProfile().getMembership().getUser().getId() : null)
                            .driverName(da != null ? da.getDriverProfile().getMembership().getUser().getFullName() : null)
                            .assignmentStatus(da != null
                                    ? (t.getStatus() == TripStatus.COMPLETED ? "COMPLETED" : da.getAssignmentStatus().name())
                                    : null)
                            .lateMinutes(late)
                            .build();
                }).toList();

        // 4. Top drivers
        List<UUID> rangeTripIds = trips.stream().map(Trip::getId).toList();
        Map<UUID, TripDriverAssignment> rangeDrivers = loadDriversByTrip(rangeTripIds);
        Map<UUID, Long> revenueByTrip = confirmedTickets.stream()
                .collect(Collectors.groupingBy(t -> t.getBooking().getTrip().getId(),
                        Collectors.summingLong(Ticket::getFareAmount)));

        Map<UUID, List<Trip>> tripsByDriverUser = new HashMap<>();
        Map<UUID, String> driverNameByUser = new HashMap<>();
        for (Trip t : trips) {
            TripDriverAssignment da = rangeDrivers.get(t.getId());
            if (da != null) {
                UUID uid = da.getDriverProfile().getMembership().getUser().getId();
                driverNameByUser.put(uid, da.getDriverProfile().getMembership().getUser().getFullName());
                tripsByDriverUser.computeIfAbsent(uid, k -> new ArrayList<>()).add(t);
            }
        }

        List<DashboardOverviewResponse.TopDriver> topDrivers = tripsByDriverUser.entrySet().stream()
                .map(e -> {
                    UUID uid = e.getKey();
                    List<Trip> dTrips = e.getValue();
                    long rev = dTrips.stream().mapToLong(t -> revenueByTrip.getOrDefault(t.getId(), 0L)).sum();
                    return DashboardOverviewResponse.TopDriver.builder()
                            .driverId(uid)
                            .driverName(driverNameByUser.get(uid))
                            .assignedTrips(dTrips.size())
                            .completedTrips(countByStatus(dTrips, TripStatus.COMPLETED))
                            .inProgressTrips(countByStatus(dTrips, TripStatus.IN_PROGRESS))
                            .scheduledTrips(countByStatus(dTrips, TripStatus.SCHEDULED))
                            .cancelledTrips(countByStatus(dTrips, TripStatus.CANCELLED))
                            .revenue(rev)
                            .rating(null)
                            .build();
                })
                .sorted(Comparator.comparingLong(DashboardOverviewResponse.TopDriver::getAssignedTrips).reversed()
                        .thenComparing(Comparator.comparingLong(DashboardOverviewResponse.TopDriver::getRevenue).reversed()))
                .limit(safeLimit)
                .toList();

        // 5. Top routes
        Map<UUID, Long> seatCountByTrip = new HashMap<>();
        if (!rangeTripIds.isEmpty()) {
            for (TripSeatRepository.TripSeatCountProjection row : tripSeatRepository.countByTripIds(rangeTripIds)) {
                seatCountByTrip.put(row.getTripId(), row.getSeatCount());
            }
        }
        Map<UUID, List<Trip>> tripsByRoute = trips.stream()
                .collect(Collectors.groupingBy(t -> t.getRoute().getId()));
        Map<UUID, List<Ticket>> ticketsByRoute = confirmedTickets.stream()
                .collect(Collectors.groupingBy(t -> t.getBooking().getTrip().getRoute().getId()));

        List<DashboardOverviewResponse.TopRoute> topRoutes = tripsByRoute.entrySet().stream()
                .map(e -> {
                    UUID rid = e.getKey();
                    List<Trip> rTrips = e.getValue();
                    Route r = rTrips.get(0).getRoute();
                    List<Ticket> rTickets = ticketsByRoute.getOrDefault(rid, List.of());
                    long totalSeats = rTrips.stream().mapToLong(t -> seatCountByTrip.getOrDefault(t.getId(), 0L)).sum();
                    Long occ = totalSeats == 0 ? null : Math.round(rTickets.size() * 100.0 / totalSeats);
                    return DashboardOverviewResponse.TopRoute.builder()
                            .routeId(rid)
                            .routeCode(r.getCode())
                            .routeName(r.getName())
                            .tripCount(rTrips.size())
                            .passengerCount(rTickets.size())
                            .revenue(rTickets.stream().mapToLong(Ticket::getFareAmount).sum())
                            .seatCount(totalSeats)
                            .occupancyRate(occ)
                            .build();
                })
                .sorted(Comparator.comparingLong(DashboardOverviewResponse.TopRoute::getRevenue).reversed())
                .limit(safeLimit)
                .toList();

        // 6. Open incidents
        List<TripIncident> openList = tripIncidentRepository.findOpenByCompanyId(
                companyId, List.of(IncidentStatus.OPEN, IncidentStatus.IN_PROGRESS));
        List<DashboardOverviewResponse.OpenIncident> openIncidents = openList.stream().map(i -> {
            long ageMins = Math.max(0, Duration.between(i.getOpenedAt(), now).toMinutes());
            return DashboardOverviewResponse.OpenIncident.builder()
                    .incidentId(i.getId())
                    .incidentCode("INC-" + i.getId().toString().substring(0, 8).toUpperCase())
                    .tripId(i.getTrip().getId())
                    .tripCode(i.getTrip().getTripCode())
                    .type(i.getIncidentType())
                    .typeLabel(incidentTypeLabel(i.getIncidentType()))
                    .description(i.getDescription())
                    .driverId(i.getReportedBy().getId())
                    .driverName(i.getReportedBy().getFullName())
                    .reportedAt(i.getOpenedAt())
                    .ageMinutes(ageMins)
                    .status(i.getStatus())
                    .build();
        }).toList();

        // 7. Account statistics (Sprint 3.1)
        List<CompanyMember> admins = companyMemberRepository.findCompanyAdmins(companyId, null, null);
        long activeAdmins = admins.stream().filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE).count();
        long suspendedAdmins = admins.stream().filter(m -> m.getStatus() == CompanyMemberStatus.SUSPENDED).count();

        List<DriverProfile> drivers = driverProfileRepository.searchByCompany(companyId, null, null, Pageable.unpaged()).getContent();
        long activeDrivers = drivers.stream().filter(d -> d.getStatus() == DriverProfileStatus.ACTIVE).count();
        long lockedDrivers = drivers.stream().filter(d -> d.getStatus() != DriverProfileStatus.ACTIVE).count();

        Specification<Booking> companyBookingsSpec = (root, query, cb) ->
                cb.equal(root.get("trip").get("route").get("company").get("id"), companyId);
        List<Booking> allCompanyBookings = bookingRepository.findAll(companyBookingsSpec);
        Map<UUID, OffsetDateTime> firstBookingByCustomer = new HashMap<>();
        for (Booking b : allCompanyBookings) {
            UUID cid = b.getCustomer().getId();
            OffsetDateTime created = b.getCreatedAt();
            firstBookingByCustomer.merge(cid, created, (a, bTime) -> a.isBefore(bTime) ? a : bTime);
        }
        long newCustomersInRange = firstBookingByCustomer.values().stream()
                .filter(firstAt -> !firstAt.isBefore(fromAt) && firstAt.isBefore(toAt))
                .count();

        DashboardOverviewResponse.AccountStats accountStats = DashboardOverviewResponse.AccountStats.builder()
                .totalAdmins(admins.size())
                .activeAdmins(activeAdmins)
                .suspendedAdmins(suspendedAdmins)
                .totalDrivers(drivers.size())
                .activeDrivers(activeDrivers)
                .lockedDrivers(lockedDrivers)
                .totalCustomers(firstBookingByCustomer.size())
                .newCustomersInRange(newCustomersInRange)
                .build();

        return DashboardOverviewResponse.builder()
                .summary(summary)
                .tripPoints(tripPoints)
                .todayTrips(todayTrips)
                .topDrivers(topDrivers)
                .topRoutes(topRoutes)
                .openIncidents(openIncidents)
                .accountStats(accountStats)
                .build();
    }

    private Map<UUID, TripVehicleAssignment> loadVehiclesByTrip(List<UUID> tripIds) {
        if (tripIds.isEmpty()) return Map.of();
        Map<UUID, TripVehicleAssignment> map = new HashMap<>();
        for (TripVehicleAssignment va : vehicleAssignmentRepository.findAllActiveByTripIds(tripIds)) {
            map.put(va.getTrip().getId(), va);
        }
        return map;
    }

    private Map<UUID, TripDriverAssignment> loadDriversByTrip(List<UUID> tripIds) {
        if (tripIds.isEmpty()) return Map.of();
        Map<UUID, TripDriverAssignment> map = new HashMap<>();
        for (TripDriverAssignment da : driverAssignmentRepository.findAllActivePrimaryByTripIds(tripIds)) {
            map.put(da.getTrip().getId(), da);
        }
        return map;
    }

    private long countByStatus(List<Trip> trips, TripStatus status) {
        return trips.stream().filter(t -> t.getStatus() == status).count();
    }

    private Double changePct(long current, long previous) {
        if (previous == 0) return null;
        return Math.round(((current - previous) * 1000.0) / previous) / 10.0;
    }

    private long computeLateMinutes(Trip t, OffsetDateTime now) {
        if (t.getActualDepartureAt() != null) {
            return Math.max(0, Duration.between(t.getDepartureAt(), t.getActualDepartureAt()).toMinutes());
        }
        if (t.getStatus() == TripStatus.SCHEDULED && now.isAfter(t.getDepartureAt())) {
            return Duration.between(t.getDepartureAt(), now).toMinutes();
        }
        return 0;
    }

    private String incidentTypeLabel(IncidentType type) {
        return switch (type) {
            case VEHICLE_BREAKDOWN -> "Hỏng xe";
            case ACCIDENT -> "Tai nạn";
            case TRAFFIC -> "Kẹt xe / Giao thông";
            case PASSENGER -> "Sự cố hành khách";
            case PASSENGER_NO_SHOW -> "Khách không đến";
            case HEALTH -> "Sức khỏe";
            case OTHER -> "Khác";
        };
    }
}
