package com.example.vivuviet.service.trip.impl;

import com.example.vivuviet.dto.request.trip.AssignTripRequest;
import com.example.vivuviet.dto.request.trip.CancelTripRequest;
import com.example.vivuviet.dto.request.trip.CreateTripRequest;
import com.example.vivuviet.dto.request.trip.UpdateTripRequest;
import com.example.vivuviet.dto.response.trip.TripDetailResponse;
import com.example.vivuviet.dto.response.trip.TripFormOptionsResponse;
import com.example.vivuviet.dto.response.trip.TripIncidentResponse;
import com.example.vivuviet.dto.response.trip.TripResponse;
import com.example.vivuviet.dto.response.trip.TripSeatResponse;
import com.example.vivuviet.entity.trip.TripIncident;
import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.booking.Booking;
import com.example.vivuviet.entity.booking.Ticket;
import com.example.vivuviet.entity.booking.TicketCollection;
import com.example.vivuviet.entity.booking.TripSeat;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.entity.company.DriverProfile;
import com.example.vivuviet.entity.route.Route;
import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.entity.trip.TripDriverAssignment;
import com.example.vivuviet.entity.trip.TripVehicleAssignment;
import com.example.vivuviet.entity.vehicle.SeatLayout;
import com.example.vivuviet.entity.vehicle.SeatLayoutSeat;
import com.example.vivuviet.entity.vehicle.Vehicle;
import com.example.vivuviet.event.TripStateChangedEvent;
import com.example.vivuviet.exception.ApplicationCode;
import com.example.vivuviet.exception.ApplicationException;
import com.example.vivuviet.repository.booking.BookingRepository;
import com.example.vivuviet.repository.booking.TicketCollectionRepository;
import com.example.vivuviet.repository.booking.TicketRepository;
import com.example.vivuviet.repository.booking.TripSeatRepository;
import com.example.vivuviet.repository.company.BusCompanyRepository;
import com.example.vivuviet.repository.company.DriverProfileRepository;
import com.example.vivuviet.repository.route.RouteRepository;
import com.example.vivuviet.repository.trip.TripDriverAssignmentRepository;
import com.example.vivuviet.repository.trip.TripHistoryEventRepository;
import com.example.vivuviet.repository.trip.TripIncidentRepository;
import com.example.vivuviet.repository.trip.TripRepository;
import com.example.vivuviet.repository.trip.TripVehicleAssignmentRepository;
import com.example.vivuviet.repository.vehicle.SeatLayoutRepository;
import com.example.vivuviet.repository.vehicle.SeatLayoutSeatRepository;
import com.example.vivuviet.repository.vehicle.VehicleRepository;
import com.example.vivuviet.service.trip.TripService;
import com.example.vivuviet.util.Enums.BookingStatus;
import com.example.vivuviet.util.Enums.BusCompanyStatus;
import com.example.vivuviet.util.Enums.CompanyMemberStatus;
import com.example.vivuviet.util.Enums.DriverAssignmentStatus;
import com.example.vivuviet.util.Enums.DriverDutyRole;
import com.example.vivuviet.util.Enums.DriverProfileStatus;
import com.example.vivuviet.util.Enums.RouteStatus;
import com.example.vivuviet.util.Enums.TicketStatus;
import com.example.vivuviet.util.Enums.TripHistoryEventType;
import com.example.vivuviet.util.Enums.TripSalesStatus;
import com.example.vivuviet.util.Enums.TripStatus;
import com.example.vivuviet.util.Enums.UserAccountStatus;
import com.example.vivuviet.util.Enums.VehicleAssignmentStatus;
import com.example.vivuviet.util.Enums.VehicleStatus;
import com.example.vivuviet.util.NormalizationUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class TripServiceImpl implements TripService {

    private static final List<TicketStatus> ACTIVE_TICKET_STATUSES =
            List.of(TicketStatus.HOLDING, TicketStatus.CONFIRMED);

    private final BusCompanyRepository busCompanyRepository;
    private final RouteRepository routeRepository;
    private final TripRepository tripRepository;
    private final TripVehicleAssignmentRepository vehicleAssignmentRepository;
    private final TripDriverAssignmentRepository driverAssignmentRepository;
    private final TripHistoryEventRepository historyEventRepository;
    private final TripIncidentRepository incidentRepository;
    private final VehicleRepository vehicleRepository;
    private final SeatLayoutRepository seatLayoutRepository;
    private final SeatLayoutSeatRepository seatLayoutSeatRepository;
    private final DriverProfileRepository driverProfileRepository;
    private final TripSeatRepository tripSeatRepository;
    private final BookingRepository bookingRepository;
    private final TicketRepository ticketRepository;
    private final TicketCollectionRepository ticketCollectionRepository;
    private final TripIncidentRepository tripIncidentRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional(readOnly = true)
    public List<TripResponse> listCompanyTrips(
            UUID companyId, LocalDate date, TripStatus status, UUID routeId, String assignmentStatus) {
        BusCompany company = requireActiveCompany(companyId);
        ZoneId zone = ZoneId.of(company.getTimezone());
        OffsetDateTime fromAt = date != null ? date.atStartOfDay(zone).toOffsetDateTime() : null;
        OffsetDateTime toAt = date != null ? date.plusDays(1).atStartOfDay(zone).toOffsetDateTime() : null;

        List<Trip> trips = tripRepository.findCompanyTrips(companyId, status, routeId, fromAt, toAt);
        if (trips.isEmpty()) return List.of();

        List<UUID> tripIds = trips.stream().map(Trip::getId).toList();
        Map<UUID, TripVehicleAssignment> vehicleByTrip = vehicleAssignmentRepository.findAllActiveByTripIds(tripIds)
                .stream().collect(Collectors.toMap(a -> a.getTrip().getId(), Function.identity(), (a, b) -> a));
        Map<UUID, TripDriverAssignment> driverByTrip = driverAssignmentRepository.findAllActivePrimaryByTripIds(tripIds)
                .stream().collect(Collectors.toMap(a -> a.getTrip().getId(), Function.identity(), (a, b) -> a));
        Map<UUID, Integer> seatCountByTrip = tripSeatRepository.countByTripIds(tripIds)
                .stream().collect(Collectors.toMap(
                        TripSeatRepository.TripSeatCountProjection::getTripId,
                        p -> (int) p.getSeatCount()));

        Map<UUID, Map<TicketStatus, Integer>> ticketCounts = ticketRepository.countActiveByTripIds(tripIds).stream()
                .collect(Collectors.groupingBy(
                        TicketRepository.TripTicketStatusCountProjection::getTripId,
                        Collectors.toMap(
                                TicketRepository.TripTicketStatusCountProjection::getStatus,
                                p -> (int) p.getTicketCount())));

        Map<UUID, TripIncidentResponse> latestIncidentByTrip = new HashMap<>();
        for (TripIncident inc : tripIncidentRepository.findAllByTripIdsWithUsers(tripIds)) {
            latestIncidentByTrip.putIfAbsent(inc.getTrip().getId(), CompanyIncidentServiceImpl.toIncidentResponse(inc));
        }

        return trips.stream()
                .filter(t -> {
                    if (assignmentStatus == null || assignmentStatus.isBlank()) return true;
                    boolean assigned = vehicleByTrip.containsKey(t.getId()) && driverByTrip.containsKey(t.getId());
                    return "ASSIGNED".equalsIgnoreCase(assignmentStatus) == assigned;
                })
                .map(t -> {
                    TripResponse dto = toBaseTripResponse(t);
                    TripVehicleAssignment va = vehicleByTrip.get(t.getId());
                    TripDriverAssignment da = driverByTrip.get(t.getId());
                    dto.setAssignment(toAssignmentSummary(t, va, da));
                    dto.setActiveIncident(latestIncidentByTrip.get(t.getId()));
                    int total = seatCountByTrip.getOrDefault(t.getId(), 0);
                    Map<TicketStatus, Integer> byStatus = ticketCounts.getOrDefault(t.getId(), Map.of());
                    TripResponse.SeatSummary summary = buildSeatSummary(
                            total,
                            byStatus.getOrDefault(TicketStatus.CONFIRMED, 0),
                            byStatus.getOrDefault(TicketStatus.HOLDING, 0));
                    dto.setSeatSummary(summary);
                    dto.setTotalSeats(summary.getTotalSeats());
                    dto.setAvailableSeats(summary.getAvailableSeats());
                    return dto;
                })
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public TripFormOptionsResponse getFormOptions(UUID companyId) {
        requireActiveCompany(companyId);
        List<TripFormOptionsResponse.RouteOption> routes = routeRepository
                .findAllByCompanyWithAreas(companyId, RouteStatus.ACTIVE, null).stream()
                .map(r -> TripFormOptionsResponse.RouteOption.builder()
                        .id(r.getId())
                        .code(r.getCode())
                        .name(r.getName())
                        .durationMinutes(r.getDurationMinutes())
                        .baseFareAmount(r.getBaseFareAmount())
                        .build())
                .toList();

        List<Vehicle> activeVehicles = vehicleRepository.searchByCompany(companyId, VehicleStatus.ACTIVE, null);
        Set<UUID> vehiclesWithLayout = activeVehicles.isEmpty() ? Set.of()
                : seatLayoutRepository.findAllByVehicleIdIn(activeVehicles.stream().map(Vehicle::getId).toList())
                .stream().map(sl -> sl.getVehicle().getId()).collect(Collectors.toSet());

        List<TripFormOptionsResponse.VehicleOption> vehicles = activeVehicles.stream()
                .map(v -> TripFormOptionsResponse.VehicleOption.builder()
                        .id(v.getId())
                        .plateNumber(v.getPlateNormalized())
                        .vehicleModel(v.getVehicleModel())
                        .passengerCapacity(v.getPassengerCapacity())
                        .hasSeatLayout(vehiclesWithLayout.contains(v.getId()))
                        .build())
                .toList();

        List<TripFormOptionsResponse.DriverOption> drivers = driverProfileRepository
                .findAllActiveByCompanyId(companyId).stream()
                .map(dp -> TripFormOptionsResponse.DriverOption.builder()
                        .driverId(dp.getMembership().getUser().getId())
                        .fullName(dp.getMembership().getUser().getFullName())
                        .licenseClass(dp.getLicenseClass())
                        .build())
                .toList();

        return TripFormOptionsResponse.builder()
                .routes(routes)
                .vehicles(vehicles)
                .drivers(drivers)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public TripDetailResponse getCompanyTripDetail(UUID companyId, UUID tripId) {
        requireActiveCompany(companyId);
        Trip trip = tripRepository.findByIdAndCompanyId(tripId, companyId)
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy chuyến xe"));

        TripVehicleAssignment va = vehicleAssignmentRepository.findActiveByTripId(tripId).orElse(null);
        TripDriverAssignment da = driverAssignmentRepository.findActiveByTripIdAndDutyRole(tripId, DriverDutyRole.PRIMARY)
                .orElse(null);
        TripResponse.AssignmentSummary assignment = toAssignmentSummary(trip, va, da);

        int totalSeats = (int) tripSeatRepository.countByTripId(tripId);
        List<Booking> bookings = bookingRepository.findAllByTripIdWithCustomer(tripId);
        List<UUID> bookingIds = bookings.stream().map(Booking::getId).toList();
        List<Ticket> tickets = bookingIds.isEmpty() ? List.of() : ticketRepository.findAllByBookingIds(bookingIds);
        List<UUID> ticketIds = tickets.stream().map(Ticket::getId).toList();
        Map<UUID, TicketCollection> collections = ticketIds.isEmpty() ? Map.of()
                : ticketCollectionRepository.findAllByTicketIdInWithCollector(ticketIds).stream()
                .collect(Collectors.toMap(TicketCollection::getTicketId, Function.identity()));

        int confirmed = (int) tickets.stream().filter(t -> t.getStatus() == TicketStatus.CONFIRMED).count();
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        int held = (int) tickets.stream()
                .filter(t -> t.getStatus() == TicketStatus.HOLDING && t.getBooking().getHoldExpiresAt().isAfter(now))
                .count();
        TripResponse.SeatSummary seatSummary = buildSeatSummary(totalSeats, confirmed, held);

        List<TripDetailResponse.PassengerItem> passengers = tickets.stream()
                .map(t -> {
                    TicketCollection col = collections.get(t.getId());
                    Booking b = t.getBooking();
                    return TripDetailResponse.PassengerItem.builder()
                            .id(t.getId())
                            .ticketCode(t.getTicketCode())
                            .bookingId(b.getId())
                            .bookingCode(b.getBookingCode())
                            .bookingStatus(b.getStatus())
                            .contactName(b.getContactName())
                            .contactPhone(b.getContactPhone())
                            .passengerName(t.getPassengerName())
                            .passengerPhone(t.getPassengerPhone())
                            .pickupAddress(t.getPickupAddress())
                            .dropoffAddress(t.getDropoffAddress())
                            .seatId(t.getTripSeat().getId())
                            .seatCode(t.getTripSeat().getSeatCode())
                            .fareAmount(t.getFareAmount())
                            .paymentCollected(col != null ? Boolean.TRUE : null)
                            .collectedAmount(col != null ? col.getCollectedAmount() : null)
                            .collectedAt(col != null ? col.getCollectedAt() : null)
                            .collectedBy(col != null ? col.getCollectedBy().getId() : null)
                            .status(t.getStatus())
                            .passengerTripStatus(t.getPassengerTripStatus())
                            .createdAt(t.getCreatedAt())
                            .build();
                })
                .toList();

        List<TripDetailResponse.HistoryItem> history = historyEventRepository
                .findAllByTripIdOrderByOccurredAtAsc(tripId).stream()
                .map(e -> TripDetailResponse.HistoryItem.builder()
                        .eventType(e.getEventType().name())
                        .title(historyTitle(e.getEventType()))
                        .occurredAt(e.getOccurredAt())
                        .actorId(e.getActorUser() != null ? e.getActorUser().getId() : null)
                        .actorName(e.getActorUser() != null ? e.getActorUser().getFullName() : null)
                        .description(e.getDescription())
                        .state("DONE")
                        .build())
                .toList();

        List<TripIncidentResponse> incidents = tripIncidentRepository.findAllByTripIdsWithUsers(List.of(tripId)).stream()
                .map(CompanyIncidentServiceImpl::toIncidentResponse)
                .toList();

        TripResponse tripDto = toBaseTripResponse(trip);
        tripDto.setAssignment(assignment);
        tripDto.setSeatSummary(seatSummary);
        tripDto.setActiveIncident(incidents.isEmpty() ? null : incidents.get(0));
        tripDto.setTotalSeats(seatSummary.getTotalSeats());
        tripDto.setAvailableSeats(seatSummary.getAvailableSeats());

        boolean isDraft = trip.getStatus() == TripStatus.DRAFT && trip.getSalesStatus() == TripSalesStatus.CLOSED;
        boolean canCancel = (trip.getStatus() == TripStatus.DRAFT || trip.getStatus() == TripStatus.SCHEDULED)
                && trip.getActualDepartureAt() == null;

        return TripDetailResponse.builder()
                .trip(tripDto)
                .timezone(trip.getRoute().getCompany().getTimezone())
                .currency(trip.getCurrency())
                .seats(seatSummary)
                .assignment(assignment)
                .ticketCount(tickets.size())
                .activeTicketCount(confirmed + held)
                .passengers(passengers)
                .incidents(incidents)
                .history(history)
                .historyComplete(!history.isEmpty())
                .actions(TripDetailResponse.Actions.builder()
                        .canEdit(isDraft)
                        .canAssign(trip.getStatus() != TripStatus.COMPLETED && trip.getStatus() != TripStatus.CANCELLED)
                        .canPublish(isDraft && va != null && da != null)
                        .canCancel(canCancel)
                        .build())
                .build();
    }

    @Override
    @Transactional
    public TripResponse createTrip(UUID companyId, CreateTripRequest request, UserAccount actor) {
        requireActiveCompany(companyId);
        Route route = requireActiveRoute(companyId, request.getRouteId());

        OffsetDateTime cutoff = request.getBookingCutoffAt() != null
                ? request.getBookingCutoffAt()
                : request.getDepartureAt().minusMinutes(30);
        validateSchedule(request.getDepartureAt(), request.getExpectedArrivalAt(), cutoff);

        String tripCode = NormalizationUtils.normalizeCode(request.getTripCode());
        if (tripCode == null) throw ApplicationException.badRequest("Mã chuyến không được để trống");
        if (tripRepository.existsByCompanyAndTripCode(companyId, tripCode)) {
            throw ApplicationException.conflict(ApplicationCode.USER_EXITS, "Mã chuyến đã tồn tại trong nhà xe");
        }

        long fareAmount = request.getFareAmount() != null ? request.getFareAmount() : route.getBaseFareAmount();
        if (fareAmount <= 0) throw ApplicationException.badRequest("Giá vé phải lớn hơn 0");

        Trip trip = new Trip();
        trip.setRoute(route);
        trip.setTripCode(tripCode);
        trip.setFareAmount(fareAmount);
        trip.setCurrency("VND");
        trip.setDepartureAt(request.getDepartureAt());
        trip.setExpectedArrivalAt(request.getExpectedArrivalAt());
        trip.setBookingCutoffAt(cutoff);
        trip.setDriverWage(request.getDriverWage() != null ? request.getDriverWage() : 0L);
        trip.setStatus(TripStatus.DRAFT);
        trip.setSalesStatus(TripSalesStatus.CLOSED);
        trip.setCreatedBy(actor);
        trip = tripRepository.saveAndFlush(trip);

        eventPublisher.publishEvent(new TripStateChangedEvent(
                trip, TripHistoryEventType.CREATED, trip.getCreatedAt(), actor, "Tạo chuyến nháp"));

        int totalSeats = (int) tripSeatRepository.countByTripId(trip.getId());
        TripResponse response = toBaseTripResponse(trip);
        response.setTotalSeats(totalSeats);
        response.setAvailableSeats(totalSeats);
        response.setSeatSummary(TripResponse.SeatSummary.builder()
                .totalSeats(totalSeats)
                .availableSeats(totalSeats)
                .heldSeats(0)
                .bookedSeats(0)
                .build());
        return response;
    }

    @Override
    @Transactional
    public TripResponse updateTrip(UUID companyId, UUID tripId, UpdateTripRequest request) {
        return updateTrip(companyId, tripId, request, null);
    }

    @Override
    @Transactional
    public TripResponse updateTrip(UUID companyId, UUID tripId, UpdateTripRequest request, UserAccount actor) {
        requireActiveCompany(companyId);
        Trip trip = tripRepository.findByIdAndCompanyIdForUpdate(tripId, companyId)
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy chuyến xe"));
        if (trip.getStatus() != TripStatus.DRAFT || trip.getSalesStatus() != TripSalesStatus.CLOSED) {
            throw ApplicationException.conflict("Chỉ được sửa chuyến ở trạng thái nháp");
        }

        if (request.getTripCode() != null) {
            String code = NormalizationUtils.normalizeCode(request.getTripCode());
            if (code == null) throw ApplicationException.badRequest("Mã chuyến không được để trống");
            if (tripRepository.existsByCompanyAndTripCodeExcluding(companyId, code, tripId)) {
                throw ApplicationException.conflict(ApplicationCode.USER_EXITS, "Mã chuyến đã tồn tại trong nhà xe");
            }
            trip.setTripCode(code);
        }
        if (request.getRouteId() != null && !request.getRouteId().equals(trip.getRoute().getId())) {
            Route route = requireActiveRoute(companyId, request.getRouteId());
            trip.setRoute(route);
            // Giá vé đi theo tuyến mới; nếu yêu cầu có gửi fareAmount thì phần bên dưới ghi đè lại.
            trip.setFareAmount(route.getBaseFareAmount());
        }
        if (request.getDepartureAt() != null) {
            Duration shift = Duration.between(trip.getDepartureAt(), request.getDepartureAt());
            trip.setDepartureAt(request.getDepartureAt());
            if (request.getExpectedArrivalAt() == null) {
                trip.setExpectedArrivalAt(trip.getExpectedArrivalAt().plus(shift));
            }
            if (request.getBookingCutoffAt() == null) {
                trip.setBookingCutoffAt(trip.getBookingCutoffAt().plus(shift));
            }
        }
        if (request.getExpectedArrivalAt() != null) trip.setExpectedArrivalAt(request.getExpectedArrivalAt());
        if (request.getBookingCutoffAt() != null) trip.setBookingCutoffAt(request.getBookingCutoffAt());
        if (request.getFareAmount() != null) trip.setFareAmount(request.getFareAmount());
        if (request.getDriverWage() != null) trip.setDriverWage(request.getDriverWage());

        validateSchedule(trip.getDepartureAt(), trip.getExpectedArrivalAt(), trip.getBookingCutoffAt());

        // Xét trùng lịch theo giờ mới với đúng xe và tài xế sau khi lưu, không phải xe và tài xế cũ.
        Vehicle newVehicle = request.getVehicleId() != null
                ? lockAssignableVehicle(companyId, request.getVehicleId()) : null;
        DriverProfile newDriver = request.getDriverId() != null
                ? lockAssignableDriver(companyId, request.getDriverId()) : null;
        TripVehicleAssignment activeVehicle = vehicleAssignmentRepository.findActiveByTripId(tripId).orElse(null);
        TripDriverAssignment activeDriver = driverAssignmentRepository
                .findActiveByTripIdAndDutyRole(tripId, DriverDutyRole.PRIMARY).orElse(null);
        UUID vehicleId = newVehicle != null ? newVehicle.getId()
                : (activeVehicle != null ? activeVehicle.getVehicle().getId() : null);
        UUID driverProfileId = newDriver != null ? newDriver.getId()
                : (activeDriver != null ? activeDriver.getDriverProfile().getId() : null);
        requireNoTimeConflict(trip, vehicleId, driverProfileId);

        trip = tripRepository.saveAndFlush(trip);
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        if (newVehicle != null) {
            activeVehicle = applyVehicle(trip, newVehicle, actor, now);
        }
        if (newDriver != null) {
            activeDriver = applyDriver(trip, newDriver, actor, now);
        }
        if (newVehicle != null || newDriver != null) {
            publishAssigned(trip, activeVehicle, activeDriver, actor, now);
        }
        return toBaseTripResponse(trip);
    }

    @Override
    @Transactional
    public TripResponse.AssignmentSummary assignTrip(
            UUID companyId, UUID tripId, AssignTripRequest request, UserAccount actor) {
        requireActiveCompany(companyId);
        Trip trip = tripRepository.findByIdAndCompanyIdForUpdate(tripId, companyId)
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy chuyến xe"));
        if (trip.getStatus() == TripStatus.COMPLETED || trip.getStatus() == TripStatus.CANCELLED) {
            throw ApplicationException.conflict("Không thể phân công chuyến đã hoàn thành hoặc đã hủy");
        }

        Vehicle vehicle = lockAssignableVehicle(companyId, request.getVehicleId());
        DriverProfile driverProfile = lockAssignableDriver(companyId, request.getDriverId());
        requireNoTimeConflict(trip, vehicle.getId(), driverProfile.getId());

        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);

        TripVehicleAssignment activeVehicle = applyVehicle(trip, vehicle, actor, now);
        TripDriverAssignment activeDriver = applyDriver(trip, driverProfile, actor, now);
        publishAssigned(trip, activeVehicle, activeDriver, actor, now);

        return toAssignmentSummary(trip, activeVehicle, activeDriver);
    }

    @Override
    @Transactional
    public TripResponse publishTrip(UUID companyId, UUID tripId, UserAccount actor) {
        requireActiveCompany(companyId);
        Trip trip = tripRepository.findByIdAndCompanyIdForUpdate(tripId, companyId)
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy chuyến xe"));
        if (trip.getStatus() == TripStatus.SCHEDULED && trip.getSalesStatus() == TripSalesStatus.OPEN) {
            return buildTripResponseWithLiveSeats(trip);
        }
        if (trip.getStatus() != TripStatus.DRAFT || trip.getSalesStatus() != TripSalesStatus.CLOSED) {
            throw ApplicationException.conflict("Chỉ được mở bán chuyến đang ở trạng thái nháp");
        }
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        if (!trip.getBookingCutoffAt().isAfter(now)) {
            throw ApplicationException.badRequest("Thời điểm khóa đặt vé phải ở tương lai khi mở bán");
        }
        TripVehicleAssignment va = vehicleAssignmentRepository.findActiveByTripId(tripId)
                .orElseThrow(() -> ApplicationException.badRequest("Cần phân công xe có sơ đồ ghế trước khi mở bán"));
        TripDriverAssignment da = driverAssignmentRepository.findActiveByTripIdAndDutyRole(tripId, DriverDutyRole.PRIMARY)
                .orElseThrow(() -> ApplicationException.badRequest("Cần phân công tài xế trước khi mở bán"));

        Vehicle vehicle = vehicleRepository.findByIdAndCompanyIdForUpdate(va.getVehicle().getId(), companyId)
                .filter(v -> v.getStatus() == VehicleStatus.ACTIVE)
                .orElseThrow(() -> ApplicationException.badRequest("Xe được phân công phải đang hoạt động"));

        DriverProfile dp = da.getDriverProfile();
        if ((dp.getStatus() != null && dp.getStatus() != DriverProfileStatus.ACTIVE)
                || (dp.getMembership() != null && dp.getMembership().getStatus() != null
                        && dp.getMembership().getStatus() != CompanyMemberStatus.ACTIVE)
                || (dp.getMembership() != null && dp.getMembership().getUser() != null
                        && dp.getMembership().getUser().getAccountStatus() != null
                        && dp.getMembership().getUser().getAccountStatus() != UserAccountStatus.ACTIVE)) {
            throw ApplicationException.conflict("Tài xế được phân công đang bị khóa hoặc ngừng hoạt động");
        }
        // Luôn khóa theo thứ tự chuyến -> xe -> tài xế để tránh deadlock với assignTrip
        driverProfileRepository.lockById(dp.getId());

        if (vehicleAssignmentRepository.hasVehicleTimeConflict(
                vehicle.getId(), VehicleAssignmentStatus.ACTIVE, tripId, trip.getDepartureAt(), trip.getExpectedArrivalAt())) {
            throw ApplicationException.conflict("Xe đang bị trùng lịch chạy với một chuyến khác");
        }
        if (driverAssignmentRepository.hasDriverTimeConflict(
                dp.getId(), tripId, trip.getDepartureAt(), trip.getExpectedArrivalAt())) {
            throw ApplicationException.conflict("Tài xế đang bị trùng lịch chạy với một chuyến khác");
        }

        snapshotSeatsForTrip(trip, vehicle);

        trip.setStatus(TripStatus.SCHEDULED);
        trip.setSalesStatus(TripSalesStatus.OPEN);
        trip = tripRepository.saveAndFlush(trip);

        eventPublisher.publishEvent(new TripStateChangedEvent(
                trip, TripHistoryEventType.PUBLISHED, now, actor, "Khách bắt đầu đặt vé"));

        return buildTripResponseWithLiveSeats(trip);
    }

    @Override
    @Transactional
    public TripResponse cancelTrip(UUID companyId, UUID tripId, CancelTripRequest request, UserAccount actor) {
        if (request == null || request.getReason() == null || request.getReason().isBlank()) {
            throw ApplicationException.badRequest("Lý do hủy chuyến không được để trống");
        }
        if (request.getReason().length() > 500) {
            throw ApplicationException.badRequest("Lý do hủy chuyến tối đa 500 ký tự");
        }
        if (request.getDescription() != null && request.getDescription().length() > 2000) {
            throw ApplicationException.badRequest("Mô tả hủy chuyến tối đa 2000 ký tự");
        }
        requireActiveCompany(companyId);
        Trip trip = tripRepository.findByIdAndCompanyIdForUpdate(tripId, companyId)
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy chuyến xe"));
        if (trip.getStatus() == TripStatus.CANCELLED) {
            return buildTripResponseWithLiveSeats(trip);
        }
        if ((trip.getStatus() != TripStatus.DRAFT && trip.getStatus() != TripStatus.SCHEDULED)
                || trip.getActualDepartureAt() != null) {
            throw ApplicationException.conflict("Chỉ được hủy chuyến chưa khởi hành");
        }

        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        List<Booking> bookings = bookingRepository.findAllByTripIdForUpdate(tripId);
        for (Booking booking : bookings) {
            if (booking.getStatus() == BookingStatus.HOLDING && !booking.getHoldExpiresAt().isAfter(now)) {
                booking.setStatus(BookingStatus.EXPIRED);
            } else if (booking.getStatus() == BookingStatus.HOLDING || booking.getStatus() == BookingStatus.CONFIRMED) {
                booking.setStatus(BookingStatus.CANCELLED);
                booking.setCancelledAt(now);
                booking.setCancelledBy(actor);
                booking.setCancellationReason(request.getReason().trim());
            }
        }
        if (!bookings.isEmpty()) {
            List<Ticket> tickets = ticketRepository.findAllByBookingIds(bookings.stream().map(Booking::getId).toList());
            for (Ticket ticket : tickets) {
                if (ticket.getStatus() != TicketStatus.HOLDING && ticket.getStatus() != TicketStatus.CONFIRMED) continue;
                if (ticket.getBooking().getStatus() == BookingStatus.EXPIRED) {
                    ticket.setStatus(TicketStatus.EXPIRED);
                } else if (ticket.getBooking().getStatus() == BookingStatus.CANCELLED) {
                    ticket.setStatus(TicketStatus.CANCELLED);
                }
            }
        }

        trip.setStatus(TripStatus.CANCELLED);
        trip.setSalesStatus(TripSalesStatus.CLOSED);
        trip.setCancelledAt(now);
        trip.setCancellationReason(request.getReason().trim());
        trip.setCancellationDescription(NormalizationUtils.trimToNull(request.getDescription()));
        trip = tripRepository.saveAndFlush(trip);

        eventPublisher.publishEvent(new TripStateChangedEvent(
                trip, TripHistoryEventType.CANCELLED, now, actor, request.getReason().trim()));

        int totalSeats = (int) tripSeatRepository.countByTripId(trip.getId());
        TripResponse response = toBaseTripResponse(trip);
        response.setTotalSeats(totalSeats);
        response.setAvailableSeats(totalSeats);
        response.setSeatSummary(TripResponse.SeatSummary.builder()
                .totalSeats(totalSeats)
                .availableSeats(totalSeats)
                .heldSeats(0)
                .bookedSeats(0)
                .build());
        return response;
    }

    @Override
    @Transactional
    public void deleteTrip(UUID companyId, UUID tripId) {
        requireActiveCompany(companyId);
        Trip trip = tripRepository.findByIdAndCompanyIdForUpdate(tripId, companyId)
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy chuyến xe"));
        if (trip.getStatus() != TripStatus.DRAFT || trip.getSalesStatus() != TripSalesStatus.CLOSED) {
            throw ApplicationException.conflict("Chỉ được xóa chuyến nháp chưa mở bán");
        }
        if (bookingRepository.countByTripId(tripId) > 0 || incidentRepository.countByTripId(tripId) > 0) {
            throw ApplicationException.conflict("Không thể xóa chuyến đã có lịch sử đặt vé hoặc sự cố");
        }
        vehicleAssignmentRepository.deleteByTripId(tripId);
        driverAssignmentRepository.deleteByTripId(tripId);
        tripSeatRepository.deleteByTripId(tripId);
        historyEventRepository.deleteByTripId(tripId);
        tripRepository.delete(trip);
        tripRepository.flush();
    }

    @Override
    @Transactional(readOnly = true)
    public List<TripResponse> searchPublicTrips(UUID originAreaId, UUID destinationAreaId, LocalDate departureDate) {
        if (originAreaId == null || destinationAreaId == null || departureDate == null) {
            throw ApplicationException.badRequest("Vui lòng cung cấp đầy đủ điểm đi, điểm đến và ngày khởi hành");
        }
        ZoneId defaultZone = ZoneId.of("Asia/Ho_Chi_Minh");
        OffsetDateTime dayStart = departureDate.atStartOfDay(defaultZone).toOffsetDateTime();
        OffsetDateTime dayEnd = departureDate.plusDays(1).atStartOfDay(defaultZone).toOffsetDateTime();
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);

        List<Trip> trips = tripRepository.searchPublicTrips(
                TripStatus.SCHEDULED, TripSalesStatus.OPEN, originAreaId, destinationAreaId, dayStart, dayEnd, now);
        if (trips.isEmpty()) return List.of();

        List<UUID> tripIds = trips.stream().map(Trip::getId).toList();
        Map<UUID, Integer> seatCountByTrip = tripSeatRepository.countByTripIds(tripIds)
                .stream().collect(Collectors.toMap(
                        TripSeatRepository.TripSeatCountProjection::getTripId,
                        p -> (int) p.getSeatCount()));
        Map<UUID, Integer> activeByTrip = ticketRepository.countActiveByTripIds(tripIds).stream()
                .collect(Collectors.groupingBy(
                        TicketRepository.TripTicketStatusCountProjection::getTripId,
                        Collectors.summingInt(p -> (int) p.getTicketCount())));

        return trips.stream().map(t -> {
            TripResponse dto = toPublicTripResponse(t);
            int total = seatCountByTrip.getOrDefault(t.getId(), 0);
            int occupied = activeByTrip.getOrDefault(t.getId(), 0);
            dto.setTotalSeats(total);
            dto.setAvailableSeats(Math.max(0, total - occupied));
            return dto;
        }).toList();
    }

    @Override
    @Transactional
    public TripResponse getPublicTrip(UUID tripId, boolean includeSeats) {
        Trip trip = tripRepository.findPublishedTripById(tripId)
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy chuyến đang mở bán"));
        TripResponse dto = toPublicTripResponse(trip);
        List<TripSeatResponse> seats = loadPublicSeats(tripId);
        int available = (int) seats.stream().filter(TripSeatResponse::isAvailable).count();
        dto.setTotalSeats(seats.size());
        dto.setAvailableSeats(available);
        if (includeSeats) {
            dto.setSeats(seats);
        }
        return dto;
    }

    @Override
    @Transactional
    public List<TripSeatResponse> getPublicTripSeats(UUID tripId) {
        tripRepository.findPublishedTripById(tripId)
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy chuyến đang mở bán"));
        return loadPublicSeats(tripId);
    }

    private List<TripSeatResponse> loadPublicSeats(UUID tripId) {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        List<Booking> expired = bookingRepository.findExpiredHolds(tripId, BookingStatus.HOLDING, now);
        for (Booking b : expired) {
            b.setStatus(BookingStatus.EXPIRED);
            List<Ticket> tks = ticketRepository.findAllByBookingId(b.getId());
            tks.forEach(tk -> tk.setStatus(TicketStatus.EXPIRED));
        }
        Set<UUID> occupiedSeatIds = ticketRepository.findAllByTripIdAndStatuses(tripId, ACTIVE_TICKET_STATUSES)
                .stream().map(t -> t.getTripSeat().getId()).collect(Collectors.toSet());

        return tripSeatRepository.findAllByTripIdOrderByRowNoAscColumnNoAsc(tripId).stream()
                .map(seat -> TripSeatResponse.builder()
                        .id(seat.getId())
                        .seatCode(seat.getSeatCode())
                        .seatClass("STANDARD")
                        .deck(1)
                        .rowNo(seat.getRowNo())
                        .columnNo(seat.getColumnNo())
                        .available(!occupiedSeatIds.contains(seat.getId()))
                        .build())
                .toList();
    }

    private void snapshotSeatsForTrip(Trip trip, Vehicle vehicle) {
        SeatLayout layout = seatLayoutRepository.findByVehicleId(vehicle.getId())
                .orElseThrow(() -> ApplicationException.badRequest("Vui lòng cấu hình sơ đồ ghế cho xe trước"));
        List<SeatLayoutSeat> configured = seatLayoutSeatRepository
                .findAllBySeatLayoutIdOrderByRowNoAscColumnNoAsc(layout.getId());
        if (configured.isEmpty() || configured.size() != vehicle.getPassengerCapacity()) {
            throw ApplicationException.badRequest("Sơ đồ ghế của xe phải khớp với sức chứa hành khách");
        }
        List<TripSeat> existing = tripSeatRepository.findAllByTripIdOrderByRowNoAscColumnNoAsc(trip.getId());
        Map<String, SeatLayoutSeat> byCode = configured.stream()
                .collect(Collectors.toMap(SeatLayoutSeat::getSeatCode, Function.identity()));
        boolean identical = existing.size() == configured.size() && existing.stream().allMatch(s -> {
            SeatLayoutSeat target = byCode.get(s.getSeatCode());
            return target != null
                    && Objects.equals(s.getRowNo(), target.getRowNo())
                    && Objects.equals(s.getColumnNo(), target.getColumnNo());
        });
        if (identical) return;
        if (bookingRepository.countByTripId(trip.getId()) > 0) {
            throw ApplicationException.conflict("Chuyến đã có đặt vé chỉ được đổi sang xe có sơ đồ ghế giống hệt");
        }
        tripSeatRepository.deleteByTripId(trip.getId());
        tripSeatRepository.flush();
        List<TripSeat> snapshot = configured.stream().map(src -> {
            TripSeat seat = new TripSeat();
            seat.setTrip(trip);
            seat.setSeatCode(src.getSeatCode());
            seat.setRowNo(src.getRowNo());
            seat.setColumnNo(src.getColumnNo());
            return seat;
        }).toList();
        tripSeatRepository.saveAllAndFlush(snapshot);
    }

    /** Khóa xe và kiểm tra xe đang hoạt động, dùng chung cho phân công và sửa chuyến nháp. */
    private Vehicle lockAssignableVehicle(UUID companyId, UUID vehicleId) {
        return vehicleRepository.findByIdAndCompanyIdForUpdate(vehicleId, companyId)
                .filter(v -> v.getStatus() == VehicleStatus.ACTIVE)
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy xe đang hoạt động thuộc nhà xe"));
    }

    private DriverProfile lockAssignableDriver(UUID companyId, UUID driverUserId) {
        DriverProfile driverProfile = driverProfileRepository.findByCompanyIdAndUserId(companyId, driverUserId)
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy tài xế thuộc nhà xe"));
        if (driverProfile.getStatus() != DriverProfileStatus.ACTIVE
                || driverProfile.getMembership().getStatus() != CompanyMemberStatus.ACTIVE
                || driverProfile.getMembership().getUser().getAccountStatus() != UserAccountStatus.ACTIVE) {
            throw ApplicationException.conflict("Tài xế đang bị khóa hoặc ngừng hoạt động");
        }
        driverProfileRepository.lockById(driverProfile.getId());
        return driverProfile;
    }

    /** vehicleId hoặc driverProfileId bằng null thì bỏ qua phần đó. */
    private void requireNoTimeConflict(Trip trip, UUID vehicleId, UUID driverProfileId) {
        if (vehicleId != null && vehicleAssignmentRepository.hasVehicleTimeConflict(
                vehicleId, VehicleAssignmentStatus.ACTIVE,
                trip.getId(), trip.getDepartureAt(), trip.getExpectedArrivalAt())) {
            throw ApplicationException.conflict("Xe đang bị trùng lịch chạy với một chuyến khác");
        }
        if (driverProfileId != null && driverAssignmentRepository.hasDriverTimeConflict(
                driverProfileId, trip.getId(), trip.getDepartureAt(), trip.getExpectedArrivalAt())) {
            throw ApplicationException.conflict("Tài xế đang bị trùng lịch chạy với một chuyến khác");
        }
    }

    /** Gán xe cho chuyến, giữ lại lịch sử xe cũ và chép sơ đồ ghế khi cần. */
    private TripVehicleAssignment applyVehicle(Trip trip, Vehicle vehicle, UserAccount actor, OffsetDateTime now) {
        TripVehicleAssignment activeVehicle = vehicleAssignmentRepository.findActiveByTripId(trip.getId()).orElse(null);
        boolean vehicleChanged = activeVehicle == null || !activeVehicle.getVehicle().getId().equals(vehicle.getId());
        if (vehicleChanged || trip.getStatus() == TripStatus.DRAFT) {
            snapshotSeatsForTrip(trip, vehicle);
        }
        if (vehicleChanged) {
            if (activeVehicle != null) {
                activeVehicle.setStatus(VehicleAssignmentStatus.REPLACED);
                activeVehicle.setUnassignedAt(now);
                vehicleAssignmentRepository.saveAndFlush(activeVehicle);
            }
            TripVehicleAssignment nextVehicle = new TripVehicleAssignment();
            nextVehicle.setTrip(trip);
            nextVehicle.setVehicle(vehicle);
            nextVehicle.setStatus(VehicleAssignmentStatus.ACTIVE);
            nextVehicle.setAssignedBy(actor);
            nextVehicle.setAssignedAt(now);
            activeVehicle = vehicleAssignmentRepository.saveAndFlush(nextVehicle);
        }
        return activeVehicle;
    }

    /** Gán tài xế chính cho chuyến, giữ lại lịch sử tài xế cũ. */
    private TripDriverAssignment applyDriver(Trip trip, DriverProfile driverProfile, UserAccount actor, OffsetDateTime now) {
        TripDriverAssignment activeDriver = driverAssignmentRepository
                .findActiveByTripIdAndDutyRole(trip.getId(), DriverDutyRole.PRIMARY).orElse(null);
        boolean driverChanged = activeDriver == null
                || !activeDriver.getDriverProfile().getId().equals(driverProfile.getId());
        if (driverChanged) {
            if (activeDriver != null) {
                activeDriver.setAssignmentStatus(DriverAssignmentStatus.REPLACED);
                driverAssignmentRepository.saveAndFlush(activeDriver);
            }
            TripDriverAssignment nextDriver = new TripDriverAssignment();
            nextDriver.setTrip(trip);
            nextDriver.setDriverProfile(driverProfile);
            nextDriver.setDutyRole(DriverDutyRole.PRIMARY);
            nextDriver.setAssignmentStatus(DriverAssignmentStatus.ASSIGNED);
            nextDriver.setAssignedBy(actor);
            nextDriver.setAssignedAt(now);
            activeDriver = driverAssignmentRepository.saveAndFlush(nextDriver);
        }
        return activeDriver;
    }

    private void publishAssigned(
            Trip trip, TripVehicleAssignment vehicle, TripDriverAssignment driver, UserAccount actor, OffsetDateTime now) {
        String description = Stream.of(
                        vehicle != null ? vehicle.getVehicle().getPlateNormalized() : null,
                        driver != null ? driver.getDriverProfile().getMembership().getUser().getFullName() : null)
                .filter(Objects::nonNull)
                .collect(Collectors.joining(" · "));
        eventPublisher.publishEvent(new TripStateChangedEvent(
                trip, TripHistoryEventType.ASSIGNED, now, actor, description));
    }

    private BusCompany requireActiveCompany(UUID companyId) {
        return busCompanyRepository.findByIdAndStatus(companyId, BusCompanyStatus.ACTIVE)
                .orElseThrow(() -> ApplicationException.notFound("Nhà xe không tồn tại hoặc đã ngừng hoạt động"));
    }

    private Route requireActiveRoute(UUID companyId, UUID routeId) {
        Route route = routeRepository.findByIdAndCompanyIdWithAreas(routeId, companyId)
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy tuyến đường"));
        if (route.getStatus() != RouteStatus.ACTIVE) {
            throw ApplicationException.badRequest("Tuyến đường đang tạm ngừng hoạt động");
        }
        return route;
    }

    private void validateSchedule(OffsetDateTime departureAt, OffsetDateTime expectedArrivalAt, OffsetDateTime bookingCutoffAt) {
        if (!expectedArrivalAt.isAfter(departureAt)) {
            throw ApplicationException.badRequest("Giờ đến dự kiến phải sau giờ khởi hành");
        }
        if (!bookingCutoffAt.isBefore(departureAt)) {
            throw ApplicationException.badRequest("Thời điểm khóa đặt vé phải trước giờ khởi hành");
        }
    }

    private TripResponse buildTripResponseWithLiveSeats(Trip trip) {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        List<Booking> expired = bookingRepository.findExpiredHolds(trip.getId(), BookingStatus.HOLDING, now);
        if (!expired.isEmpty()) {
            for (Booking b : expired) {
                b.setStatus(BookingStatus.EXPIRED);
                List<Ticket> tks = ticketRepository.findAllByBookingId(b.getId());
                tks.forEach(tk -> {
                    if (tk.getStatus() == TicketStatus.HOLDING) {
                        tk.setStatus(TicketStatus.EXPIRED);
                    }
                });
                ticketRepository.saveAllAndFlush(tks);
            }
            bookingRepository.saveAllAndFlush(expired);
        }

        int totalSeats = (int) tripSeatRepository.countByTripId(trip.getId());
        int confirmed = 0;
        int held = 0;
        for (TicketRepository.TripTicketStatusCountProjection row :
                ticketRepository.countActiveByTripIds(List.of(trip.getId()))) {
            if (row.getStatus() == TicketStatus.CONFIRMED) {
                confirmed += (int) row.getTicketCount();
            } else if (row.getStatus() == TicketStatus.HOLDING) {
                held += (int) row.getTicketCount();
            }
        }
        TripResponse.SeatSummary summary = buildSeatSummary(totalSeats, confirmed, held);
        TripResponse response = toBaseTripResponse(trip);
        response.setTotalSeats(summary.getTotalSeats());
        response.setAvailableSeats(summary.getAvailableSeats());
        response.setSeatSummary(summary);
        return response;
    }

    private TripResponse toPublicTripResponse(Trip t) {
        TripResponse dto = toBaseTripResponse(t);
        dto.setDriverWage(null);
        return dto;
    }

    private TripResponse toBaseTripResponse(Trip t) {
        Route r = t.getRoute();
        return TripResponse.builder()
                .id(t.getId())
                .companyId(r.getCompany().getId())
                .companyName(r.getCompany().getName())
                .routeId(r.getId())
                .routeCode(r.getCode())
                .routeName(r.getName())
                .originAreaId(r.getOriginArea().getId())
                .originAreaName(r.getOriginArea().getName())
                .destinationAreaId(r.getDestinationArea().getId())
                .destinationAreaName(r.getDestinationArea().getName())
                .tripCode(t.getTripCode())
                .departureAt(t.getDepartureAt())
                .expectedArrivalAt(t.getExpectedArrivalAt())
                .actualDepartureAt(t.getActualDepartureAt())
                .actualArrivalAt(t.getActualArrivalAt())
                .bookingCutoffAt(t.getBookingCutoffAt())
                .baseFareAmount(t.getFareAmount())
                .driverWage(t.getDriverWage())
                .currency(t.getCurrency())
                .status(t.getStatus())
                .salesStatus(t.getSalesStatus())
                .cancelledAt(t.getCancelledAt())
                .cancellationReason(t.getCancellationReason())
                .cancellationDescription(t.getCancellationDescription())
                .createdAt(t.getCreatedAt())
                .updatedAt(t.getUpdatedAt())
                .build();
    }

    private TripResponse.AssignmentSummary toAssignmentSummary(
            Trip trip, TripVehicleAssignment va, TripDriverAssignment da) {
        if (va == null && da == null) return null;
        String effectiveStatus = null;
        if (da != null) {
            effectiveStatus = trip.getStatus() == TripStatus.COMPLETED
                    ? "COMPLETED"
                    : da.getAssignmentStatus().name();
        }
        UserAccount driverUser = da != null ? da.getDriverProfile().getMembership().getUser() : null;
        UserAccount assignedBy = da != null && da.getAssignedBy() != null
                ? da.getAssignedBy()
                : (va != null ? va.getAssignedBy() : null);

        return TripResponse.AssignmentSummary.builder()
                .vehicleId(va != null ? va.getVehicle().getId() : null)
                .plateNumber(va != null ? va.getVehicle().getPlateNormalized() : null)
                .vehicleModel(va != null ? va.getVehicle().getVehicleModel() : null)
                .passengerCapacity(va != null ? va.getVehicle().getPassengerCapacity() : null)
                .driverId(driverUser != null ? driverUser.getId() : null)
                .driverName(driverUser != null ? driverUser.getFullName() : null)
                .driverPhone(driverUser != null ? driverUser.getPhone() : null)
                .assignmentStatus(effectiveStatus)
                .assignedAt(da != null ? da.getAssignedAt() : (va != null ? va.getAssignedAt() : null))
                .acceptedAt(da != null ? da.getAcceptedAt() : null)
                .rejectionReason(da != null ? da.getRejectionReason() : null)
                .assignedBy(assignedBy != null ? assignedBy.getId() : null)
                .assignedByName(assignedBy != null ? assignedBy.getFullName() : null)
                .active(va != null && da != null)
                .build();
    }

    private TripResponse.SeatSummary buildSeatSummary(int totalSeats, int confirmedSeats, int heldSeats) {
        int occupied = confirmedSeats + heldSeats;
        int available = Math.max(0, totalSeats - occupied);
        double rate = totalSeats == 0 ? 0.0 : Math.round((occupied * 1000.0) / totalSeats) / 10.0;
        return TripResponse.SeatSummary.builder()
                .totalSeats(totalSeats)
                .confirmedSeats(confirmedSeats)
                .heldSeats(heldSeats)
                .occupiedSeats(occupied)
                .bookedSeats(occupied)
                .availableSeats(available)
                .occupancyRate(rate)
                .build();
    }

    private String historyTitle(TripHistoryEventType type) {
        return switch (type) {
            case CREATED -> "Tạo chuyến";
            case ASSIGNED -> "Phân công xe & tài xế";
            case PUBLISHED -> "Mở bán chuyến";
            case ACCEPTED -> "Tài xế nhận chuyến";
            case REJECTED -> "Tài xế từ chối chuyến";
            case STARTED -> "Chuyến xuất bến";
            case COMPLETED -> "Hoàn thành chuyến";
            case CANCELLED -> "Hủy chuyến";
        };
    }
}
