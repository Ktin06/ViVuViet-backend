package com.example.vivuviet.service.driver;

import com.example.vivuviet.dto.request.driver.CollectPaymentRequest;
import com.example.vivuviet.dto.request.driver.CreateIncidentRequest;
import com.example.vivuviet.dto.request.driver.RejectTripRequest;
import com.example.vivuviet.dto.request.driver.UpdateAssignmentStatusRequest;
import com.example.vivuviet.dto.request.driver.UpdateDriverProfileRequest;
import com.example.vivuviet.dto.request.driver.UpdatePassengerStatusRequest;
import com.example.vivuviet.dto.request.driver.UpdateTripStatusRequest;
import com.example.vivuviet.dto.response.booking.TicketResponse;
import com.example.vivuviet.dto.response.driver.CompanyDriverDetailResponse;
import com.example.vivuviet.dto.response.driver.CompanyDriverResponse;
import com.example.vivuviet.dto.response.driver.DriverTripResponse;
import com.example.vivuviet.dto.response.driver.DriverVehicleOverviewResponse;
import com.example.vivuviet.dto.response.vehicle.VehicleDocumentResponse;
import com.example.vivuviet.dto.response.vehicle.VehicleResponse;
import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.booking.Ticket;
import com.example.vivuviet.entity.booking.TicketCollection;
import com.example.vivuviet.entity.company.DriverProfile;
import com.example.vivuviet.entity.route.Route;
import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.entity.trip.TripDriverAssignment;
import com.example.vivuviet.entity.trip.TripIncident;
import com.example.vivuviet.entity.trip.TripVehicleAssignment;
import com.example.vivuviet.entity.vehicle.SeatLayout;
import com.example.vivuviet.entity.vehicle.Vehicle;
import com.example.vivuviet.entity.vehicle.VehicleDocument;
import com.example.vivuviet.event.TripStateChangedEvent;
import com.example.vivuviet.exception.ApplicationException;
import com.example.vivuviet.repository.booking.TicketCollectionRepository;
import com.example.vivuviet.repository.booking.TicketRepository;
import com.example.vivuviet.repository.company.DriverProfileRepository;
import com.example.vivuviet.repository.trip.TripDriverAssignmentRepository;
import com.example.vivuviet.repository.trip.TripIncidentRepository;
import com.example.vivuviet.repository.trip.TripRepository;
import com.example.vivuviet.repository.trip.TripVehicleAssignmentRepository;
import com.example.vivuviet.repository.vehicle.SeatLayoutRepository;
import com.example.vivuviet.repository.vehicle.SeatLayoutSeatRepository;
import com.example.vivuviet.repository.vehicle.VehicleDocumentRepository;
import com.example.vivuviet.service.vehicle.VehicleServiceImpl;
import com.example.vivuviet.util.Enums.*;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DriverServiceImpl implements DriverService {

    private final DriverProfileRepository driverProfileRepository;
    private final TripDriverAssignmentRepository driverAssignmentRepository;
    private final TripVehicleAssignmentRepository vehicleAssignmentRepository;
    private final TripRepository tripRepository;
    private final TicketRepository ticketRepository;
    private final TicketCollectionRepository ticketCollectionRepository;
    private final TripIncidentRepository tripIncidentRepository;
    private final VehicleDocumentRepository vehicleDocumentRepository;
    private final SeatLayoutRepository seatLayoutRepository;
    private final SeatLayoutSeatRepository seatLayoutSeatRepository;
    private final CompanyDriverServiceImpl companyDriverService;
    private final VehicleServiceImpl vehicleService;
    private final ApplicationEventPublisher eventPublisher;

    @Value("${app.trip.max-early-departure-minutes:60}")
    private long maxEarlyDepartureMinutes = 0;

    @Override
    @Transactional(readOnly = true)
    public CompanyDriverResponse getMyDriverProfile(UserAccount user) {
        DriverProfile profile = requireActiveDriverProfile(user);
        OffsetDateTime since = OffsetDateTime.now(ZoneOffset.UTC).minusDays(30);
        long tripCount30 = driverAssignmentRepository.countRecentTripsByProfiles(List.of(profile.getId()), since)
                .stream().mapToLong(TripDriverAssignmentRepository.DriverTripCountProjection::getTripCount).sum();
        return companyDriverService.toDriverResponse(profile, tripCount30);
    }

    @Override
    @Transactional
    public CompanyDriverResponse updateMyDriverProfile(UserAccount user, UpdateDriverProfileRequest request) {
        DriverProfile profile = requireActiveDriverProfile(user);
        if (request.getLicenseNumber() != null
                || request.getLicenseClass() != null
                || request.getLicenseExpiresOn() != null) {
            throw ApplicationException.forbidden("Tài xế không có quyền tự chỉnh sửa thông tin giấy phép lái xe");
        }
        if (request.getEmployeeCode() != null) {
            String trimmed = request.getEmployeeCode().trim();
            profile.setEmployeeCode(trimmed.isEmpty() ? null : trimmed);
            driverProfileRepository.saveAndFlush(profile);
        }
        return companyDriverService.toDriverResponse(profile, 0L);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DriverTripResponse> listMyDriverTrips(UserAccount user, LocalDate from, LocalDate to, TripStatus status) {
        if (from != null && to != null && from.isAfter(to)) {
            throw ApplicationException.badRequest("Ngày bắt đầu không được lớn hơn ngày kết thúc");
        }
        DriverProfile profile = requireActiveDriverProfile(user);
        ZoneId zoneId = ZoneId.of(profile.getMembership().getCompany().getTimezone());
        OffsetDateTime fromAt = from != null ? from.atStartOfDay(zoneId).toOffsetDateTime() : null;
        OffsetDateTime toAt = to != null ? to.plusDays(1).atStartOfDay(zoneId).toOffsetDateTime() : null;

        List<TripDriverAssignment> assignments = driverAssignmentRepository.findDriverSchedule(
                profile.getId(), fromAt, toAt, status);
        if (assignments.isEmpty()) {
            return List.of();
        }

        List<UUID> tripIds = assignments.stream().map(a -> a.getTrip().getId()).toList();
        Map<UUID, TripVehicleAssignment> vehicleByTrip = new HashMap<>();
        for (TripVehicleAssignment va : vehicleAssignmentRepository.findAllActiveByTripIds(tripIds)) {
            vehicleByTrip.put(va.getTrip().getId(), va);
        }
        Map<UUID, Long> confirmedTicketCount = new HashMap<>();
        for (TicketRepository.TripTicketStatusCountProjection row : ticketRepository.countActiveByTripIds(tripIds)) {
            if (row.getStatus() == TicketStatus.CONFIRMED) {
                confirmedTicketCount.put(row.getTripId(), row.getTicketCount());
            }
        }

        return assignments.stream().map(a -> {
            Trip t = a.getTrip();
            TripVehicleAssignment va = vehicleByTrip.get(t.getId());
            int pax = confirmedTicketCount.getOrDefault(t.getId(), 0L).intValue();
            return toSummaryResponse(a, va, pax, pax * t.getFareAmount(), 0L, null, null);
        }).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public DriverTripResponse getMyDriverTripDetail(UserAccount user, UUID tripId) {
        DriverProfile profile = requireActiveDriverProfile(user);
        TripDriverAssignment assignment = requireDriverAssignment(profile, tripId);
        return buildDetailedTripResponse(assignment);
    }

    @Override
    @Transactional
    public DriverTripResponse acceptTrip(UserAccount user, UUID tripId) {
        DriverProfile profile = requireActiveDriverProfile(user);
        TripDriverAssignment assignment = requireDriverAssignment(profile, tripId);
        Trip trip = assignment.getTrip();

        if (trip.getStatus() != TripStatus.SCHEDULED) {
            throw ApplicationException.conflict("Chỉ được nhận chuyến đang ở trạng thái đã lên lịch");
        }
        if (assignment.getAssignmentStatus() == DriverAssignmentStatus.ACCEPTED) {
            return buildDetailedTripResponse(assignment);
        }
        if (assignment.getAssignmentStatus() != DriverAssignmentStatus.ASSIGNED) {
            throw ApplicationException.conflict("Lệnh điều động không ở trạng thái chờ xác nhận");
        }

        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        assignment.setAssignmentStatus(DriverAssignmentStatus.ACCEPTED);
        assignment.setAcceptedAt(now);
        driverAssignmentRepository.saveAndFlush(assignment);

        eventPublisher.publishEvent(new TripStateChangedEvent(
                trip, TripHistoryEventType.ACCEPTED, now, user, "Tài xế đã xác nhận nhận chuyến"));
        return buildDetailedTripResponse(assignment);
    }

    @Override
    @Transactional
    public DriverTripResponse rejectTrip(UserAccount user, UUID tripId, RejectTripRequest request) {
        DriverProfile profile = requireActiveDriverProfile(user);
        TripDriverAssignment assignment = requireDriverAssignment(profile, tripId);
        Trip trip = assignment.getTrip();

        if (trip.getStatus() != TripStatus.SCHEDULED) {
            throw ApplicationException.conflict("Chỉ được từ chối chuyến đang ở trạng thái đã lên lịch");
        }
        if (assignment.getAssignmentStatus() != DriverAssignmentStatus.ASSIGNED) {
            throw ApplicationException.conflict("Chỉ được từ chối lệnh điều động khi đang chờ xác nhận");
        }

        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        assignment.setAssignmentStatus(DriverAssignmentStatus.REJECTED);
        assignment.setRejectionReason(request.getReason().trim());
        driverAssignmentRepository.saveAndFlush(assignment);

        eventPublisher.publishEvent(new TripStateChangedEvent(
                trip, TripHistoryEventType.REJECTED, now, user, "Tài xế từ chối chuyến: " + request.getReason().trim()));
        return buildDetailedTripResponse(assignment);
    }

    @Override
    @Transactional
    public DriverTripResponse updateAssignmentStatus(UserAccount user, UUID tripId, UpdateAssignmentStatusRequest request) {
        DriverProfile profile = requireActiveDriverProfile(user);
        TripDriverAssignment assignment = requireDriverAssignment(profile, tripId);
        Trip trip = assignment.getTrip();

        if (trip.getStatus() != TripStatus.SCHEDULED) {
            throw ApplicationException.conflict("Chỉ cập nhật trạng thái chuẩn bị trước khi xuất bến");
        }

        DriverAssignmentStatus current = assignment.getAssignmentStatus();
        DriverAssignmentStatus target = request.getStatus();
        boolean valid = (current == DriverAssignmentStatus.ACCEPTED && target == DriverAssignmentStatus.PREPARING)
                || (current == DriverAssignmentStatus.PREPARING && target == DriverAssignmentStatus.ARRIVED)
                || (current == target);
        if (!valid) {
            throw ApplicationException.conflict("Chuyển trạng thái chuẩn bị không hợp lệ (ACCEPTED -> PREPARING -> ARRIVED)");
        }

        assignment.setAssignmentStatus(target);
        driverAssignmentRepository.saveAndFlush(assignment);
        return buildDetailedTripResponse(assignment);
    }

    @Override
    @Transactional
    public DriverTripResponse updateTripStatus(UserAccount user, UUID tripId, UpdateTripStatusRequest request) {
        DriverProfile profile = requireActiveDriverProfile(user);
        // Khóa chuyến trước khi đọc phân công: phải đợi việc hủy chuyến xong rồi mới xét trạng thái,
        // và Hibernate không giữ lại bản chuyến đọc từ trước khi có khóa.
        tripRepository.findAssignedTripForUpdate(tripId, profile.getId());
        TripDriverAssignment assignment = requireDriverAssignment(profile, tripId);
        Trip trip = assignment.getTrip();

        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        OffsetDateTime actualAt = request.getActualAt() != null ? request.getActualAt() : now;
        if (actualAt.isAfter(now.plusMinutes(1))) {
            throw ApplicationException.badRequest("Thời điểm thực tế không được lớn hơn hiện tại quá 1 phút");
        }

        TripStatus target = request.getStatus();
        if (target == TripStatus.IN_PROGRESS) {
            if (trip.getStatus() != TripStatus.SCHEDULED) {
                throw ApplicationException.conflict("Chỉ có thể xuất bến chuyến đang ở trạng thái đã lên lịch");
            }
            if (assignment.getAssignmentStatus() == DriverAssignmentStatus.ASSIGNED) {
                throw ApplicationException.conflict("Vui lòng xác nhận nhận chuyến trước khi xuất bến");
            }
            if (maxEarlyDepartureMinutes > 0 && trip.getDepartureAt() != null) {
                OffsetDateTime earliestAllowed = trip.getDepartureAt().minusMinutes(maxEarlyDepartureMinutes);
                if (now.isBefore(earliestAllowed)) {
                    throw ApplicationException.conflict(
                            "Chưa đến thời điểm được phép xuất bến (chỉ được xuất bến trước giờ khởi hành tối đa "
                                    + maxEarlyDepartureMinutes + " phút)");
                }
            }
            trip.setStatus(TripStatus.IN_PROGRESS);
            trip.setSalesStatus(TripSalesStatus.CLOSED);
            trip.setActualDepartureAt(actualAt);
            tripRepository.saveAndFlush(trip);

            eventPublisher.publishEvent(new TripStateChangedEvent(
                    trip, TripHistoryEventType.STARTED, actualAt, user, "Xe đã xuất bến"));
        } else if (target == TripStatus.COMPLETED) {
            if (trip.getStatus() != TripStatus.IN_PROGRESS) {
                throw ApplicationException.conflict("Chỉ có thể hoàn thành chuyến đang vận hành");
            }
            if (trip.getActualDepartureAt() != null && actualAt.isBefore(trip.getActualDepartureAt())) {
                throw ApplicationException.badRequest("Thời điểm đến thực tế phải lớn hơn hoặc bằng thời điểm xuất bến");
            }
            trip.setStatus(TripStatus.COMPLETED);
            trip.setActualArrivalAt(actualAt);
            tripRepository.saveAndFlush(trip);

            eventPublisher.publishEvent(new TripStateChangedEvent(
                    trip, TripHistoryEventType.COMPLETED, actualAt, user, "Chuyến xe đã hoàn thành"));
        } else {
            throw ApplicationException.badRequest("Tài xế chỉ được chuyển chuyến sang IN_PROGRESS hoặc COMPLETED");
        }

        return buildDetailedTripResponse(assignment);
    }

    @Override
    @Transactional
    public TicketResponse updatePassengerStatus(
            UserAccount user, UUID tripId, UUID ticketId, UpdatePassengerStatusRequest request) {
        DriverProfile profile = requireActiveDriverProfile(user);
        TripDriverAssignment assignment = requireDriverAssignment(profile, tripId);
        Trip trip = assignment.getTrip();

        if (trip.getStatus() != TripStatus.IN_PROGRESS) {
            throw ApplicationException.conflict("Chỉ cập nhật trạng thái đón/trả khách khi chuyến đang chạy");
        }

        Ticket ticket = ticketRepository.findByIdAndTripId(ticketId, tripId)
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy vé trên chuyến này"));
        if (ticket.getStatus() != TicketStatus.CONFIRMED) {
            throw ApplicationException.conflict("Chỉ cập nhật hành khách có vé đã xác nhận");
        }

        PassengerTripStatus current = ticket.getPassengerTripStatus();
        PassengerTripStatus target = request.getStatus();
        boolean valid = (current == PassengerTripStatus.WAITING_PICKUP
                && (target == PassengerTripStatus.PICKED_UP || target == PassengerTripStatus.NO_SHOW))
                || (current == PassengerTripStatus.PICKED_UP && target == PassengerTripStatus.DROPPED_OFF)
                || (current == target);
        if (!valid) {
            throw ApplicationException.conflict("Chuyển trạng thái hành khách không hợp lệ");
        }

        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        ticket.setPassengerTripStatus(target);
        if (target == PassengerTripStatus.PICKED_UP && ticket.getBoardedAt() == null) {
            ticket.setBoardedAt(now);
        }
        if (target == PassengerTripStatus.DROPPED_OFF && ticket.getCompletedAt() == null) {
            ticket.setCompletedAt(now);
        }
        ticketRepository.saveAndFlush(ticket);

        TicketCollection col = ticketCollectionRepository.findById(ticket.getId()).orElse(null);
        return toTicketResponse(ticket, col);
    }

    @Override
    @Transactional
    public TicketResponse collectPayment(UserAccount user, UUID tripId, UUID ticketId, CollectPaymentRequest request) {
        DriverProfile profile = requireActiveDriverProfile(user);
        TripDriverAssignment assignment = requireDriverAssignment(profile, tripId);
        Trip trip = assignment.getTrip();

        if (trip.getStatus() != TripStatus.SCHEDULED
                && trip.getStatus() != TripStatus.IN_PROGRESS
                && trip.getStatus() != TripStatus.COMPLETED) {
            throw ApplicationException.conflict("Không thể thu tiền cho chuyến ở trạng thái này");
        }

        Ticket ticket = ticketRepository.findByIdAndTripIdForUpdate(ticketId, tripId)
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy vé trên chuyến này"));
        if (ticket.getStatus() != TicketStatus.CONFIRMED) {
            throw ApplicationException.conflict("Chỉ được thu tiền cho vé đã xác nhận");
        }
        if (!request.getCollectedAmount().equals(ticket.getFareAmount())) {
            throw ApplicationException.conflict("Số tiền thu phải bằng giá vé " + ticket.getFareAmount() + "đ");
        }

        TicketCollection existing = ticketCollectionRepository.findById(ticket.getId()).orElse(null);
        if (existing != null) {
            if (existing.getCollectedAmount().equals(request.getCollectedAmount())) {
                return toTicketResponse(ticket, existing);
            }
            throw ApplicationException.conflict("Vé đã được ghi nhận thu " + existing.getCollectedAmount() + "đ trước đó");
        }

        TicketCollection collection = new TicketCollection();
        collection.setTicket(ticket);
        collection.setCollectedAmount(request.getCollectedAmount());
        collection.setCollectedBy(user);
        collection.setCollectedAt(OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS));
        try {
            collection = ticketCollectionRepository.saveAndFlush(collection);
        } catch (DataIntegrityViolationException ex) {
            throw ApplicationException.conflict("Vé đã được ghi nhận thu trước đó");
        }

        return toTicketResponse(ticket, collection);
    }

    @Override
    @Transactional
    public DriverTripResponse.IncidentItem reportIncident(UserAccount user, UUID tripId, CreateIncidentRequest request) {
        DriverProfile profile = requireActiveDriverProfile(user);
        TripDriverAssignment assignment = requireDriverAssignment(profile, tripId);

        TripIncident incident = new TripIncident();
        incident.setTrip(assignment.getTrip());
        incident.setReportedBy(user);
        incident.setIncidentType(request.getType());
        incident.setDescription(request.getDescription().trim());
        incident.setStatus(IncidentStatus.OPEN);
        incident.setOpenedAt(OffsetDateTime.now(ZoneOffset.UTC));
        incident = tripIncidentRepository.saveAndFlush(incident);

        return DriverTripResponse.IncidentItem.builder()
                .id(incident.getId())
                .type(incident.getIncidentType())
                .description(incident.getDescription())
                .status(incident.getStatus())
                .openedAt(incident.getOpenedAt())
                .resolvedAt(incident.getResolvedAt())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public DriverVehicleOverviewResponse getMyDriverVehicle(UserAccount user) {
        DriverProfile profile = requireActiveDriverProfile(user);
        List<TripDriverAssignment> recent = driverAssignmentRepository
                .findRecentTripsByDriverProfileId(profile.getId(), PageRequest.of(0, 10))
                .getContent();

        Vehicle vehicle = null;
        if (!recent.isEmpty()) {
            List<UUID> tripIds = recent.stream().map(a -> a.getTrip().getId()).toList();
            List<TripVehicleAssignment> vas = vehicleAssignmentRepository.findAllActiveByTripIds(tripIds);
            if (!vas.isEmpty()) {
                vehicle = vas.get(0).getVehicle();
            }
        }

        VehicleResponse vehicleDto = null;
        List<VehicleDocumentResponse> docDtos = List.of();
        if (vehicle != null) {
            List<VehicleDocument> docs = vehicleDocumentRepository.findAllByVehicleIdOrderByDocumentTypeAsc(vehicle.getId());
            LocalDate inspectionExpires = docs.stream()
                    .filter(d -> d.getDocumentType() == VehicleDocumentType.INSPECTION)
                    .map(VehicleDocument::getExpiresOn)
                    .findFirst()
                    .orElse(null);
            SeatLayout layout = seatLayoutRepository.findByVehicleId(vehicle.getId()).orElse(null);
            long seatCount = layout != null ? seatLayoutSeatRepository.countBySeatLayoutId(layout.getId()) : 0;
            vehicleDto = vehicleService.toVehicleResponse(vehicle, inspectionExpires, layout != null, seatCount);
            docDtos = docs.stream().map(vehicleService::toDocumentResponse).toList();
        }

        List<CompanyDriverDetailResponse.RecentTripItem> recentTrips = recent.stream().map(a -> {
            Trip t = a.getTrip();
            return CompanyDriverDetailResponse.RecentTripItem.builder()
                    .tripId(t.getId())
                    .tripCode(t.getTripCode())
                    .routeName(t.getRoute().getName())
                    .departureAt(t.getDepartureAt())
                    .expectedArrivalAt(t.getExpectedArrivalAt())
                    .tripStatus(t.getStatus())
                    .assignmentStatus(t.getStatus() == TripStatus.COMPLETED ? "COMPLETED" : a.getAssignmentStatus().name())
                    .build();
        }).toList();

        return DriverVehicleOverviewResponse.builder()
                .vehicle(vehicleDto)
                .documents(docDtos)
                .recentTrips(recentTrips)
                .build();
    }

    private DriverProfile requireActiveDriverProfile(UserAccount user) {
        return driverProfileRepository.findActiveByUserId(user.getId())
                .orElseThrow(() -> ApplicationException.forbidden("Tài khoản hiện tại không có hồ sơ tài xế hoạt động"));
    }

    private TripDriverAssignment requireDriverAssignment(DriverProfile profile, UUID tripId) {
        return driverAssignmentRepository.findActiveForDriverAndTrip(profile.getId(), tripId)
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy chuyến xe được phân công cho bạn"));
    }

    private DriverTripResponse buildDetailedTripResponse(TripDriverAssignment assignment) {
        Trip trip = assignment.getTrip();
        TripVehicleAssignment va = vehicleAssignmentRepository.findActiveByTripId(trip.getId()).orElse(null);
        List<Ticket> tickets = ticketRepository.findAllByTripIdAndStatuses(
                trip.getId(), List.of(TicketStatus.CONFIRMED));

        Map<UUID, TicketCollection> collections = new HashMap<>();
        if (!tickets.isEmpty()) {
            for (TicketCollection tc : ticketCollectionRepository.findAllByTicketIdInWithCollector(
                    tickets.stream().map(Ticket::getId).toList())) {
                collections.put(tc.getTicketId(), tc);
            }
        }

        long expectedRev = tickets.stream().mapToLong(Ticket::getFareAmount).sum();
        long collectedRev = collections.values().stream().mapToLong(TicketCollection::getCollectedAmount).sum();
        List<TicketResponse> passengerDtos = tickets.stream()
                .map(t -> toTicketResponse(t, collections.get(t.getId())))
                .toList();

        List<DriverTripResponse.IncidentItem> incidents = tripIncidentRepository
                .findAllByTripIdOrderByOpenedAtDesc(trip.getId()).stream()
                .map(i -> DriverTripResponse.IncidentItem.builder()
                        .id(i.getId())
                        .type(i.getIncidentType())
                        .description(i.getDescription())
                        .status(i.getStatus())
                        .openedAt(i.getOpenedAt())
                        .resolvedAt(i.getResolvedAt())
                        .build())
                .toList();

        return toSummaryResponse(assignment, va, tickets.size(), expectedRev, collectedRev, passengerDtos, incidents);
    }

    private DriverTripResponse toSummaryResponse(
            TripDriverAssignment assignment, TripVehicleAssignment va,
            int passengerCount, long expectedRev, long collectedRev,
            List<TicketResponse> passengers, List<DriverTripResponse.IncidentItem> incidents) {
        Trip trip = assignment.getTrip();
        Route route = trip.getRoute();
        String assignStatus = trip.getStatus() == TripStatus.COMPLETED
                ? "COMPLETED"
                : assignment.getAssignmentStatus().name();

        return DriverTripResponse.builder()
                .tripId(trip.getId())
                .tripCode(trip.getTripCode())
                .companyId(route.getCompany().getId())
                .companyName(route.getCompany().getName())
                .routeId(route.getId())
                .routeCode(route.getCode())
                .routeName(route.getName())
                .originAreaName(route.getOriginArea().getName())
                .destinationAreaName(route.getDestinationArea().getName())
                .distanceKm(route.getDistanceKm())
                .durationMinutes(route.getDurationMinutes())
                .departureAt(trip.getDepartureAt())
                .expectedArrivalAt(trip.getExpectedArrivalAt())
                .actualDepartureAt(trip.getActualDepartureAt())
                .actualArrivalAt(trip.getActualArrivalAt())
                .baseFareAmount(trip.getFareAmount())
                .driverWage(trip.getDriverWage())
                .currency(trip.getCurrency())
                .tripStatus(trip.getStatus())
                .assignmentStatus(assignStatus)
                .assignedAt(assignment.getAssignedAt())
                .acceptedAt(assignment.getAcceptedAt())
                .vehicleId(va != null ? va.getVehicle().getId() : null)
                .vehiclePlate(va != null ? va.getVehicle().getPlateNormalized() : null)
                .vehicleModel(va != null ? va.getVehicle().getVehicleModel() : null)
                .vehicleCapacity(va != null ? va.getVehicle().getPassengerCapacity() : null)
                .passengerCount(passengerCount)
                .expectedRevenue(expectedRev)
                .collectedRevenue(collectedRev)
                .passengers(passengers)
                .incidents(incidents)
                .build();
    }

    private TicketResponse toTicketResponse(Ticket t, TicketCollection col) {
        return TicketResponse.builder()
                .id(t.getId())
                .ticketCode(t.getTicketCode())
                .seatId(t.getTripSeat().getId())
                .seatCode(t.getTripSeat().getSeatCode())
                .rowNo(t.getTripSeat().getRowNo())
                .columnNo(t.getTripSeat().getColumnNo())
                .passengerName(t.getPassengerName())
                .passengerPhone(t.getPassengerPhone())
                .pickupAddress(t.getPickupAddress())
                .dropoffAddress(t.getDropoffAddress())
                .fareAmount(t.getFareAmount())
                .status(t.getStatus())
                .passengerTripStatus(t.getPassengerTripStatus())
                .boardedAt(t.getBoardedAt())
                .completedAt(t.getCompletedAt())
                .paymentCollected(col != null)
                .collectedAmount(col != null ? col.getCollectedAmount() : null)
                .collectedAt(col != null ? col.getCollectedAt() : null)
                .collectedBy(col != null ? col.getCollectedBy().getId() : null)
                .build();
    }
}
