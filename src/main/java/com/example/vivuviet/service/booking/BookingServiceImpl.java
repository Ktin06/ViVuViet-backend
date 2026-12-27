package com.example.vivuviet.service.booking;

import com.example.vivuviet.dto.request.booking.CancelBookingRequest;
import com.example.vivuviet.dto.request.booking.CreateBookingRequest;
import com.example.vivuviet.dto.response.PageResponse;
import com.example.vivuviet.dto.response.booking.BookingResponse;
import com.example.vivuviet.dto.response.booking.CompanyBookingDetailResponse;
import com.example.vivuviet.dto.response.booking.CompanyBookingListResponse;
import com.example.vivuviet.dto.response.booking.TicketResponse;
import com.example.vivuviet.dto.response.trip.TripDetailResponse;
import com.example.vivuviet.dto.response.trip.TripResponse;
import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.booking.Booking;
import com.example.vivuviet.entity.booking.Ticket;
import com.example.vivuviet.entity.booking.TicketCollection;
import com.example.vivuviet.entity.booking.TripSeat;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.entity.route.Route;
import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.entity.trip.TripDriverAssignment;
import com.example.vivuviet.entity.trip.TripVehicleAssignment;
import com.example.vivuviet.exception.ApplicationException;
import com.example.vivuviet.repository.booking.BookingRepository;
import com.example.vivuviet.repository.booking.TicketCollectionRepository;
import com.example.vivuviet.repository.booking.TicketRepository;
import com.example.vivuviet.repository.booking.TripSeatRepository;
import com.example.vivuviet.repository.company.BusCompanyRepository;
import com.example.vivuviet.repository.trip.TripDriverAssignmentRepository;
import com.example.vivuviet.repository.trip.TripHistoryEventRepository;
import com.example.vivuviet.repository.trip.TripRepository;
import com.example.vivuviet.repository.trip.TripVehicleAssignmentRepository;
import com.example.vivuviet.strategy.booking.BookingViewFilterRegistry;
import com.example.vivuviet.strategy.pricing.FarePricingStrategy;
import com.example.vivuviet.util.Enums.*;
import com.example.vivuviet.util.NormalizationUtils;
import jakarta.persistence.criteria.Join;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class BookingServiceImpl implements BookingService {

    private static final int HOLD_MINUTES = 5;
    private static final Pattern PHONE_PATTERN = Pattern.compile("^\\+?[0-9]{9,15}$");

    private final BookingRepository bookingRepository;
    private final TicketRepository ticketRepository;
    private final TicketCollectionRepository ticketCollectionRepository;
    private final TripRepository tripRepository;
    private final TripSeatRepository tripSeatRepository;
    private final BusCompanyRepository busCompanyRepository;
    private final TripVehicleAssignmentRepository vehicleAssignmentRepository;
    private final TripDriverAssignmentRepository driverAssignmentRepository;
    private final TripHistoryEventRepository historyEventRepository;
    private final FarePricingStrategy farePricingStrategy;
    private final BookingViewFilterRegistry viewFilterRegistry;

    @Override
    @Transactional
    public BookingResponse createBooking(UserAccount customer, CreateBookingRequest request) {
        String contactName = NormalizationUtils.trimToNull(request.getContactName());
        if (contactName == null) {
            throw ApplicationException.badRequest("Tên người liên hệ không được để trống");
        }
        String contactPhone = NormalizationUtils.trimToNull(request.getContactPhone());
        if (contactPhone == null || !PHONE_PATTERN.matcher(contactPhone).matches()) {
            throw ApplicationException.badRequest("Số điện thoại liên hệ không hợp lệ");
        }
        String contactEmail = NormalizationUtils.normalizeEmail(request.getContactEmail());
        if (contactEmail != null && !contactEmail.contains("@")) {
            throw ApplicationException.badRequest("Email liên hệ không hợp lệ");
        }

        List<CreateBookingRequest.PassengerItem> items = request.getPassengers();
        Set<UUID> seatIds = new HashSet<>();
        for (CreateBookingRequest.PassengerItem item : items) {
            if (NormalizationUtils.trimToNull(item.getPassengerName()) == null) {
                throw ApplicationException.badRequest("Tên hành khách không được để trống");
            }
            if (NormalizationUtils.trimToNull(item.getPickupAddress()) == null) {
                throw ApplicationException.badRequest("Điểm đón không được để trống");
            }
            if (NormalizationUtils.trimToNull(item.getDropoffAddress()) == null) {
                throw ApplicationException.badRequest("Điểm trả không được để trống");
            }
            String pPhone = NormalizationUtils.trimToNull(item.getPassengerPhone());
            if (pPhone != null && !PHONE_PATTERN.matcher(pPhone).matches()) {
                throw ApplicationException.badRequest("Số điện thoại hành khách không hợp lệ");
            }
            if (!seatIds.add(item.getSeatId())) {
                throw ApplicationException.badRequest("Không được chọn trùng ghế trong cùng một đơn đặt vé");
            }
        }

        Trip trip = tripRepository.findPublishedTripByIdForUpdate(request.getTripId())
                .orElseThrow(() -> ApplicationException.notFound("Chuyến xe không tồn tại hoặc chưa mở bán"));

        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        if (!trip.getBookingCutoffAt().isAfter(now) || !trip.getDepartureAt().isAfter(now)) {
            throw ApplicationException.conflict("Chuyến xe đã hết thời hạn đặt vé");
        }

        expireHolds(trip.getId(), now);

        Map<UUID, TripSeat> seatMap = tripSeatRepository.findAllByTripIdOrderByRowNoAscColumnNoAsc(trip.getId())
                .stream()
                .collect(Collectors.toMap(TripSeat::getId, Function.identity()));

        for (UUID seatId : seatIds) {
            if (!seatMap.containsKey(seatId)) {
                throw ApplicationException.badRequest("Ghế được chọn không thuộc chuyến xe này");
            }
        }

        List<Ticket> activeTickets = ticketRepository.findAllByTripIdAndStatuses(
                trip.getId(), List.of(TicketStatus.HOLDING, TicketStatus.CONFIRMED));
        Set<UUID> occupiedSeatIds = activeTickets.stream()
                .map(t -> t.getTripSeat().getId())
                .collect(Collectors.toSet());

        for (UUID seatId : seatIds) {
            if (occupiedSeatIds.contains(seatId)) {
                throw ApplicationException.conflict("Ghế " + seatMap.get(seatId).getSeatCode() + " đã có người giữ hoặc đặt");
            }
        }

        Booking booking = new Booking();
        booking.setTrip(trip);
        booking.setCustomer(customer);
        booking.setBookingCode(generateUniqueBookingCode());
        booking.setContactName(contactName);
        booking.setContactPhone(contactPhone);
        booking.setContactEmail(contactEmail);
        booking.setStatus(BookingStatus.HOLDING);
        booking.setHoldExpiresAt(now.plusMinutes(HOLD_MINUTES));

        try {
            booking = bookingRepository.saveAndFlush(booking);

            List<Ticket> savedTickets = new ArrayList<>();
            for (CreateBookingRequest.PassengerItem item : items) {
                TripSeat seat = seatMap.get(item.getSeatId());
                long fare = farePricingStrategy.calculateSeatFare(trip, seat);

                Ticket ticket = new Ticket();
                ticket.setBooking(booking);
                ticket.setTripSeat(seat);
                ticket.setTicketCode(generateUniqueTicketCode());
                ticket.setPassengerName(item.getPassengerName().trim());
                ticket.setPassengerPhone(NormalizationUtils.trimToNull(item.getPassengerPhone()));
                ticket.setPickupAddress(item.getPickupAddress().trim());
                ticket.setDropoffAddress(item.getDropoffAddress().trim());
                ticket.setFareAmount(fare);
                ticket.setStatus(TicketStatus.HOLDING);
                ticket.setPassengerTripStatus(PassengerTripStatus.WAITING_PICKUP);
                savedTickets.add(ticket);
            }
            savedTickets = ticketRepository.saveAllAndFlush(savedTickets);

            return toBookingResponse(booking, savedTickets, Map.of(), now, false);
        } catch (DataIntegrityViolationException ex) {
            String causeMsg = ex.getMostSpecificCause() != null ? ex.getMostSpecificCause().getMessage() : "";
            if (causeMsg != null && causeMsg.contains("uk_tickets_active_seat")) {
                throw ApplicationException.conflict("Ghế vừa được hành khách khác đặt, vui lòng chọn ghế khác");
            }
            throw ex;
        }
    }

    @Override
    @Transactional(noRollbackFor = ApplicationException.class)
    public BookingResponse confirmBooking(UserAccount customer, UUID bookingId) {
        Booking booking = bookingRepository.findByIdAndCustomerIdForUpdate(bookingId, customer.getId())
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy đơn đặt vé"));

        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        List<Ticket> tickets = ticketRepository.findAllByBookingId(booking.getId());

        if (booking.getStatus() == BookingStatus.CONFIRMED) {
            return toBookingResponse(booking, tickets, loadCollections(tickets), now, false);
        }
        if (booking.getStatus() == BookingStatus.CANCELLED || booking.getStatus() == BookingStatus.EXPIRED) {
            throw ApplicationException.conflict("Đơn đặt vé đã hết hạn hoặc đã bị hủy");
        }
        Trip trip = booking.getTrip();
        if (trip.getStatus() != TripStatus.SCHEDULED
                || trip.getSalesStatus() != TripSalesStatus.OPEN
                || trip.getActualDepartureAt() != null) {
            throw ApplicationException.conflict("Chuyến xe đã xuất bến hoặc đã ngừng mở bán, không thể xác nhận giữ chỗ");
        }
        if (!booking.getHoldExpiresAt().isAfter(now)) {
            booking.setStatus(BookingStatus.EXPIRED);
            for (Ticket t : tickets) {
                t.setStatus(TicketStatus.EXPIRED);
            }
            bookingRepository.saveAndFlush(booking);
            ticketRepository.saveAllAndFlush(tickets);
            throw ApplicationException.conflict("Thời gian giữ chỗ 5 phút đã hết, vui lòng đặt lại");
        }

        booking.setStatus(BookingStatus.CONFIRMED);
        booking.setConfirmedAt(now);
        for (Ticket t : tickets) {
            t.setStatus(TicketStatus.CONFIRMED);
        }
        bookingRepository.saveAndFlush(booking);
        ticketRepository.saveAllAndFlush(tickets);

        return toBookingResponse(booking, tickets, loadCollections(tickets), now, false);
    }

    @Override
    @Transactional
    public BookingResponse cancelCustomerBooking(UserAccount customer, UUID bookingId, CancelBookingRequest request) {
        if (request != null && request.getReason() != null && request.getReason().length() > 500) {
            throw ApplicationException.badRequest("Lý do hủy tối đa 500 ký tự");
        }
        Booking booking = bookingRepository.findByIdAndCustomerIdForUpdate(bookingId, customer.getId())
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy đơn đặt vé"));

        String reason = (request != null && request.getReason() != null && !request.getReason().isBlank())
                ? request.getReason().trim()
                : "Khách hàng tự hủy";
        return performCancel(booking, customer, reason, false);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<BookingResponse> listCustomerBookings(
            UserAccount customer, BookingStatus status, UUID routeId, String q, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        String pattern = NormalizationUtils.toLikePattern(q);

        Page<Booking> bookingPage = bookingRepository.searchByCustomer(
                customer.getId(), status, routeId, pattern, PageRequest.of(safePage, safeSize));

        List<Booking> content = bookingPage.getContent();
        Map<UUID, List<Ticket>> ticketsByBooking = loadTicketsByBookingIds(content);
        Map<UUID, TicketCollection> collections = loadCollections(
                ticketsByBooking.values().stream().flatMap(List::stream).toList());
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);

        List<BookingResponse> items = content.stream()
                .map(b -> toBookingResponse(b, ticketsByBooking.getOrDefault(b.getId(), List.of()), collections, now, false))
                .toList();

        return PageResponse.<BookingResponse>builder()
                .content(items)
                .page(safePage)
                .size(safeSize)
                .totalElements(bookingPage.getTotalElements())
                .totalPages(bookingPage.getTotalPages())
                .first(bookingPage.isFirst())
                .last(bookingPage.isLast())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public BookingResponse getCustomerBooking(UserAccount customer, UUID bookingId) {
        Booking booking = bookingRepository.findByIdAndCustomerId(bookingId, customer.getId())
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy đơn đặt vé"));
        List<Ticket> tickets = ticketRepository.findAllByBookingId(booking.getId());
        return toBookingResponse(booking, tickets, loadCollections(tickets), OffsetDateTime.now(ZoneOffset.UTC), false);
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyBookingListResponse listCompanyBookings(
            UUID companyId, BookingViewStatus viewStatus, UUID routeId, UUID tripId, UUID customerId,
            LocalDate fromDate, LocalDate toDate, LocalDate departureFrom, LocalDate departureTo,
            String q, int page, int size) {
        BusCompany company = busCompanyRepository.findById(companyId)
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy nhà xe"));

        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        ZoneId zoneId = ZoneId.of(company.getTimezone());
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);

        Specification<Booking> baseSpec = buildCompanyBaseSpec(
                companyId, routeId, tripId, customerId, fromDate, toDate, departureFrom, departureTo, q, zoneId);
        Specification<Booking> pageSpec = viewStatus != null
                ? baseSpec.and(viewFilterRegistry.specificationFor(viewStatus, now))
                : baseSpec;

        Page<Booking> bookingPage = bookingRepository.findAll(
                pageSpec, PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt")));

        List<Booking> pageContent = bookingPage.getContent();
        Map<UUID, List<Ticket>> pageTickets = loadTicketsByBookingIds(pageContent);
        Map<UUID, TicketCollection> pageCollections = loadCollections(
                pageTickets.values().stream().flatMap(List::stream).toList());

        List<BookingResponse> items = pageContent.stream()
                .map(b -> toBookingResponse(b, pageTickets.getOrDefault(b.getId(), List.of()), pageCollections, now))
                .toList();

        // Status counts across all 7 tabs using Strategy Pattern
        Map<BookingViewStatus, Long> statusCounts = new EnumMap<>(BookingViewStatus.class);
        for (BookingViewStatus vs : BookingViewStatus.values()) {
            long count = bookingRepository.count(baseSpec.and(viewFilterRegistry.specificationFor(vs, now)));
            statusCounts.put(vs, count);
        }

        // Today statistics
        LocalDate today = LocalDate.now(zoneId);
        OffsetDateTime todayStart = today.atStartOfDay(zoneId).toOffsetDateTime();
        OffsetDateTime todayEnd = today.plusDays(1).atStartOfDay(zoneId).toOffsetDateTime();
        Specification<Booking> todaySpec = (root, query, cb) -> cb.and(
                cb.equal(root.get("trip").get("route").get("company").get("id"), companyId),
                cb.greaterThanOrEqualTo(root.get("createdAt"), todayStart),
                cb.lessThan(root.get("createdAt"), todayEnd)
        );
        List<Booking> todayBookings = bookingRepository.findAll(todaySpec);
        Map<UUID, List<Ticket>> todayTicketsMap = loadTicketsByBookingIds(todayBookings);
        List<Ticket> todayAllTickets = todayTicketsMap.values().stream().flatMap(List::stream).toList();
        Map<UUID, TicketCollection> todayCollections = loadCollections(todayAllTickets);

        long confirmedToday = todayBookings.stream().filter(b -> b.getStatus() == BookingStatus.CONFIRMED).count();
        long cancelledToday = todayBookings.stream().filter(b -> b.getStatus() == BookingStatus.CANCELLED).count();
        long confirmedTicketsToday = todayAllTickets.stream()
                .filter(t -> t.getStatus() == TicketStatus.CONFIRMED)
                .count();
        long quotedRevenueToday = todayAllTickets.stream()
                .filter(t -> t.getStatus() == TicketStatus.CONFIRMED)
                .mapToLong(Ticket::getFareAmount)
                .sum();
        long collectedRevenueToday = todayCollections.values().stream()
                .mapToLong(TicketCollection::getCollectedAmount)
                .sum();

        return CompanyBookingListResponse.builder()
                .page(PageResponse.<BookingResponse>builder()
                        .content(items)
                        .page(safePage)
                        .size(safeSize)
                        .totalElements(bookingPage.getTotalElements())
                        .totalPages(bookingPage.getTotalPages())
                        .first(bookingPage.isFirst())
                        .last(bookingPage.isLast())
                        .build())
                .statusCounts(statusCounts)
                .statistics(CompanyBookingListResponse.TodayStatistics.builder()
                        .totalBookingsToday(todayBookings.size())
                        .confirmedBookingsToday(confirmedToday)
                        .cancelledBookingsToday(cancelledToday)
                        .totalTicketsToday(confirmedTicketsToday)
                        .quotedRevenueToday(quotedRevenueToday)
                        .collectedRevenueToday(collectedRevenueToday)
                        .build())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyBookingDetailResponse getCompanyBookingDetail(UUID companyId, UUID bookingId) {
        Booking booking = bookingRepository.findByIdAndCompanyId(bookingId, companyId)
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy đơn đặt vé"));

        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        List<Ticket> tickets = ticketRepository.findAllByBookingId(booking.getId());
        Map<UUID, TicketCollection> collections = loadCollections(tickets);
        UUID tripId = booking.getTrip().getId();

        TripVehicleAssignment va = vehicleAssignmentRepository.findActiveByTripId(tripId).orElse(null);
        TripDriverAssignment da = driverAssignmentRepository.findActiveByTripIdAndDutyRole(tripId, DriverDutyRole.PRIMARY).orElse(null);

        TripResponse.AssignmentSummary assignment = (va == null && da == null) ? null : TripResponse.AssignmentSummary.builder()
                .vehicleId(va != null ? va.getVehicle().getId() : null)
                .plateNumber(va != null ? va.getVehicle().getPlateNormalized() : null)
                .vehicleModel(va != null ? va.getVehicle().getVehicleModel() : null)
                .passengerCapacity(va != null ? va.getVehicle().getPassengerCapacity() : null)
                .driverId(da != null ? da.getDriverProfile().getMembership().getUser().getId() : null)
                .driverName(da != null ? da.getDriverProfile().getMembership().getUser().getFullName() : null)
                .driverPhone(da != null ? da.getDriverProfile().getMembership().getUser().getPhone() : null)
                .assignmentStatus(da != null
                        ? (booking.getTrip().getStatus() == TripStatus.COMPLETED ? "COMPLETED" : da.getAssignmentStatus().name())
                        : null)
                .active(true)
                .build();

        List<TripDetailResponse.HistoryItem> history = historyEventRepository
                .findAllByTripIdOrderByOccurredAtAsc(tripId).stream()
                .map(e -> TripDetailResponse.HistoryItem.builder()
                        .eventType(e.getEventType().name())
                        .title(e.getEventType().name())
                        .occurredAt(e.getOccurredAt())
                        .actorId(e.getActorUser() != null ? e.getActorUser().getId() : null)
                        .actorName(e.getActorUser() != null ? e.getActorUser().getFullName() : null)
                        .description(e.getDescription())
                        .state("DONE")
                        .build())
                .toList();

        return CompanyBookingDetailResponse.builder()
                .booking(toBookingResponse(booking, tickets, collections, now))
                .assignment(assignment)
                .history(history)
                .build();
    }

    @Override
    @Transactional
    public BookingResponse cancelCompanyBooking(UUID companyId, UUID bookingId, CancelBookingRequest request, UserAccount actor) {
        if (request == null || request.getReason() == null || request.getReason().isBlank()) {
            throw ApplicationException.badRequest("Vui lòng nhập lý do hủy đơn");
        }
        if (request.getReason().length() > 500) {
            throw ApplicationException.badRequest("Lý do hủy tối đa 500 ký tự");
        }
        Booking booking = bookingRepository.findByIdAndCompanyIdForUpdate(bookingId, companyId)
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy đơn đặt vé"));
        return performCancel(booking, actor, request.getReason().trim(), true);
    }

    private BookingResponse performCancel(Booking booking, UserAccount actor, String reason, boolean adminAction) {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        // Tài xế thu tiền khóa dòng vé (collectPayment). Khóa cùng dòng đó trước khi đọc khoản thu
        // để không hủy đơn khi tiền đang được ghi nhận dở.
        ticketRepository.findAllByBookingIdForUpdate(booking.getId());
        List<Ticket> tickets = ticketRepository.findAllByBookingId(booking.getId());
        Map<UUID, TicketCollection> collections = loadCollections(tickets);

        if (booking.getStatus() == BookingStatus.CANCELLED) {
            return toBookingResponse(booking, tickets, collections, now, adminAction);
        }
        if (booking.getStatus() == BookingStatus.EXPIRED) {
            throw ApplicationException.conflict("Không thể hủy đơn đặt vé đã hết hạn");
        }

        Trip trip = booking.getTrip();
        if (trip.getStatus() == TripStatus.IN_PROGRESS
                || trip.getStatus() == TripStatus.COMPLETED
                || trip.getActualDepartureAt() != null) {
            throw ApplicationException.conflict("Không thể hủy đơn đặt vé khi chuyến xe đã xuất bến hoặc đã hoàn thành");
        }

        boolean passengerBoarded = tickets.stream().anyMatch(t ->
                t.getPassengerTripStatus() == PassengerTripStatus.PICKED_UP
                        || t.getPassengerTripStatus() == PassengerTripStatus.DROPPED_OFF);
        if (passengerBoarded) {
            throw ApplicationException.conflict("Không thể hủy đơn đặt vé khi hành khách đã lên xe hoặc đã trả khách");
        }

        if (!adminAction && !collections.isEmpty()) {
            throw ApplicationException.conflict("Không thể tự hủy đơn đặt vé đã thu tiền, vui lòng liên hệ nhà xe");
        }

        booking.setStatus(BookingStatus.CANCELLED);
        booking.setCancelledAt(now);
        booking.setCancelledBy(actor);
        booking.setCancellationReason(reason);
        for (Ticket t : tickets) {
            t.setStatus(TicketStatus.CANCELLED);
        }
        bookingRepository.saveAndFlush(booking);
        ticketRepository.saveAllAndFlush(tickets);

        return toBookingResponse(booking, tickets, collections, now, adminAction);
    }

    private void expireHolds(UUID tripId, OffsetDateTime now) {
        List<Booking> expiredBookings = bookingRepository.findExpiredHolds(tripId, BookingStatus.HOLDING, now);
        if (expiredBookings.isEmpty()) {
            return;
        }
        List<UUID> ids = expiredBookings.stream().map(Booking::getId).toList();
        for (Booking b : expiredBookings) {
            b.setStatus(BookingStatus.EXPIRED);
        }
        List<Ticket> tickets = ticketRepository.findAllByBookingIds(ids);
        for (Ticket t : tickets) {
            if (t.getStatus() == TicketStatus.HOLDING) {
                t.setStatus(TicketStatus.EXPIRED);
            }
        }
        bookingRepository.saveAllAndFlush(expiredBookings);
        ticketRepository.saveAllAndFlush(tickets);
    }

    private Specification<Booking> buildCompanyBaseSpec(
            UUID companyId, UUID routeId, UUID tripId, UUID customerId,
            LocalDate fromDate, LocalDate toDate, LocalDate departureFrom, LocalDate departureTo,
            String q, ZoneId zoneId) {
        return (root, query, cb) -> {
            List<jakarta.persistence.criteria.Predicate> predicates = new ArrayList<>();
            Join<Booking, Trip> tripJoin = root.join("trip");
            Join<Trip, Route> routeJoin = tripJoin.join("route");
            predicates.add(cb.equal(routeJoin.get("company").get("id"), companyId));
            if (routeId != null) {
                predicates.add(cb.equal(routeJoin.get("id"), routeId));
            }
            if (tripId != null) {
                predicates.add(cb.equal(tripJoin.get("id"), tripId));
            }
            if (customerId != null) {
                predicates.add(cb.equal(root.get("customer").get("id"), customerId));
            }
            if (fromDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), fromDate.atStartOfDay(zoneId).toOffsetDateTime()));
            }
            if (toDate != null) {
                predicates.add(cb.lessThan(root.get("createdAt"), toDate.plusDays(1).atStartOfDay(zoneId).toOffsetDateTime()));
            }
            if (departureFrom != null) {
                predicates.add(cb.greaterThanOrEqualTo(tripJoin.get("departureAt"), departureFrom.atStartOfDay(zoneId).toOffsetDateTime()));
            }
            if (departureTo != null) {
                predicates.add(cb.lessThan(tripJoin.get("departureAt"), departureTo.plusDays(1).atStartOfDay(zoneId).toOffsetDateTime()));
            }
            String pattern = NormalizationUtils.toLikePattern(q);
            if (pattern != null) {
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("bookingCode")), pattern, '!'),
                        cb.like(cb.lower(root.get("contactName")), pattern, '!'),
                        cb.like(cb.lower(root.get("contactPhone")), pattern, '!'),
                        cb.like(cb.lower(tripJoin.get("tripCode")), pattern, '!')
                ));
            }
            return cb.and(predicates.toArray(new jakarta.persistence.criteria.Predicate[0]));
        };
    }

    private Map<UUID, List<Ticket>> loadTicketsByBookingIds(List<Booking> bookings) {
        if (bookings.isEmpty()) return Map.of();
        List<UUID> ids = bookings.stream().map(Booking::getId).toList();
        return ticketRepository.findAllByBookingIds(ids).stream()
                .collect(Collectors.groupingBy(t -> t.getBooking().getId()));
    }

    private Map<UUID, TicketCollection> loadCollections(List<Ticket> tickets) {
        if (tickets.isEmpty()) return Map.of();
        List<UUID> ids = tickets.stream().map(Ticket::getId).toList();
        Map<UUID, TicketCollection> map = new HashMap<>();
        for (TicketCollection tc : ticketCollectionRepository.findAllByTicketIdInWithCollector(ids)) {
            map.put(tc.getTicketId(), tc);
        }
        return map;
    }

    public BookingResponse toBookingResponse(
            Booking booking, List<Ticket> tickets, Map<UUID, TicketCollection> collections, OffsetDateTime now) {
        return toBookingResponse(booking, tickets, collections, now, true);
    }

    public BookingResponse toBookingResponse(
            Booking booking, List<Ticket> tickets, Map<UUID, TicketCollection> collections,
            OffsetDateTime now, boolean includeInternalActors) {
        Trip trip = booking.getTrip();
        Route route = trip.getRoute();
        long quotedTotal = tickets.stream().mapToLong(Ticket::getFareAmount).sum();

        List<TicketResponse> ticketResponses = tickets.stream().map(t -> {
            TicketCollection col = collections.get(t.getId());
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
                    .collectedBy(includeInternalActors && col != null && col.getCollectedBy() != null
                            ? col.getCollectedBy().getId()
                            : null)
                    .build();
        }).toList();

        TripResponse tripSummary = TripResponse.builder()
                .id(trip.getId())
                .tripCode(trip.getTripCode())
                .companyId(route.getCompany().getId())
                .companyName(route.getCompany().getName())
                .routeId(route.getId())
                .routeCode(route.getCode())
                .routeName(route.getName())
                .originAreaId(route.getOriginArea().getId())
                .originAreaName(route.getOriginArea().getName())
                .destinationAreaId(route.getDestinationArea().getId())
                .destinationAreaName(route.getDestinationArea().getName())
                .departureAt(trip.getDepartureAt())
                .expectedArrivalAt(trip.getExpectedArrivalAt())
                .bookingCutoffAt(trip.getBookingCutoffAt())
                .baseFareAmount(trip.getFareAmount())
                .currency(trip.getCurrency())
                .status(trip.getStatus())
                .salesStatus(trip.getSalesStatus())
                .build();

        return BookingResponse.builder()
                .id(booking.getId())
                .bookingCode(booking.getBookingCode())
                .tripId(trip.getId())
                .customerId(booking.getCustomer().getId())
                .contactName(booking.getContactName())
                .contactPhone(booking.getContactPhone())
                .contactEmail(booking.getContactEmail())
                .status(booking.getStatus())
                .viewStatus(viewFilterRegistry.resolveViewStatus(booking, tickets, now))
                .quotedTotalAmount(quotedTotal)
                .currency(trip.getCurrency())
                .holdExpiresAt(booking.getHoldExpiresAt())
                .confirmedAt(booking.getConfirmedAt())
                .cancelledAt(booking.getCancelledAt())
                .cancelledBy(includeInternalActors && booking.getCancelledBy() != null
                        ? booking.getCancelledBy().getId()
                        : null)
                .cancellationReason(booking.getCancellationReason())
                .createdAt(booking.getCreatedAt())
                .trip(tripSummary)
                .tickets(ticketResponses)
                .build();
    }

    private String generateUniqueBookingCode() {
        String code;
        do {
            code = "BK" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
        } while (bookingRepository.existsByBookingCode(code));
        return code;
    }

    private String generateUniqueTicketCode() {
        String code;
        do {
            code = "TK" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
        } while (ticketRepository.existsByTicketCode(code));
        return code;
    }
}
