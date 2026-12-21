package com.example.vivuviet.unit.service;

import com.example.vivuviet.dto.request.booking.CancelBookingRequest;
import com.example.vivuviet.dto.request.booking.CreateBookingRequest;
import com.example.vivuviet.dto.response.booking.BookingResponse;
import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.booking.Booking;
import com.example.vivuviet.entity.booking.Ticket;
import com.example.vivuviet.entity.booking.TicketCollection;
import com.example.vivuviet.entity.booking.TripSeat;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.entity.route.Area;
import com.example.vivuviet.entity.route.Route;
import com.example.vivuviet.entity.trip.Trip;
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
import com.example.vivuviet.service.booking.BookingServiceImpl;
import com.example.vivuviet.strategy.booking.BookingViewFilterRegistry;
import com.example.vivuviet.strategy.pricing.FarePricingStrategy;
import com.example.vivuviet.util.Enums.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BookingServiceImplTest {

    @Mock private BookingRepository bookingRepository;
    @Mock private TicketRepository ticketRepository;
    @Mock private TicketCollectionRepository ticketCollectionRepository;
    @Mock private TripRepository tripRepository;
    @Mock private TripSeatRepository tripSeatRepository;
    @Mock private BusCompanyRepository busCompanyRepository;
    @Mock private TripVehicleAssignmentRepository vehicleAssignmentRepository;
    @Mock private TripDriverAssignmentRepository driverAssignmentRepository;
    @Mock private TripHistoryEventRepository historyEventRepository;
    @Mock private FarePricingStrategy farePricingStrategy;
    @Mock private BookingViewFilterRegistry viewFilterRegistry;

    @InjectMocks private BookingServiceImpl bookingService;

    private UserAccount customer;
    private Trip trip;
    private TripSeat seatA1;

    @BeforeEach
    void setUp() {
        customer = new UserAccount();
        customer.setId(UUID.randomUUID());
        customer.setFullName("Khach A");
        customer.setPhone("0911223344");

        BusCompany company = new BusCompany();
        company.setId(UUID.randomUUID());
        company.setName("ViVu");
        company.setHotline("19001000");

        Area origin = new Area();
        origin.setId(UUID.randomUUID());
        origin.setName("Hà Nội");
        Area dest = new Area();
        dest.setId(UUID.randomUUID());
        dest.setName("Nam Định");

        Route route = new Route();
        route.setId(UUID.randomUUID());
        route.setCompany(company);
        route.setName("HN-ND");
        route.setOriginArea(origin);
        route.setDestinationArea(dest);

        trip = new Trip();
        trip.setId(UUID.randomUUID());
        trip.setRoute(route);
        trip.setTripCode("TRIP-100");
        trip.setFareAmount(120_000L);
        trip.setCurrency("VND");
        trip.setStatus(TripStatus.SCHEDULED);
        trip.setSalesStatus(TripSalesStatus.OPEN);
        trip.setDepartureAt(OffsetDateTime.now(ZoneOffset.UTC).plusDays(2));
        trip.setExpectedArrivalAt(OffsetDateTime.now(ZoneOffset.UTC).plusDays(2).plusHours(2));
        trip.setBookingCutoffAt(OffsetDateTime.now(ZoneOffset.UTC).plusDays(2).minusHours(1));

        seatA1 = new TripSeat();
        seatA1.setId(UUID.randomUUID());
        seatA1.setTrip(trip);
        seatA1.setSeatCode("A1");
        seatA1.setRowNo(1);
        seatA1.setColumnNo(1);
    }

    @Test
    void createBooking_validSeats_createsHoldingBookingAndTickets() {
        CreateBookingRequest req = buildRequest(seatA1.getId());
        when(tripRepository.findPublishedTripByIdForUpdate(trip.getId())).thenReturn(Optional.of(trip));
        when(bookingRepository.findExpiredHolds(eq(trip.getId()), eq(BookingStatus.HOLDING), any()))
                .thenReturn(List.of());
        when(tripSeatRepository.findAllByTripIdOrderByRowNoAscColumnNoAsc(trip.getId()))
                .thenReturn(List.of(seatA1));
        when(ticketRepository.findAllByTripIdAndStatuses(eq(trip.getId()), any())).thenReturn(List.of());
        when(farePricingStrategy.calculateSeatFare(trip, seatA1)).thenReturn(120_000L);
        when(bookingRepository.saveAndFlush(any(Booking.class))).thenAnswer(inv -> {
            Booking b = inv.getArgument(0);
            b.setId(UUID.randomUUID());
            return b;
        });
        when(ticketRepository.saveAllAndFlush(any())).thenAnswer(inv -> {
            @SuppressWarnings("unchecked")
            List<Ticket> list = inv.getArgument(0);
            list.forEach(t -> t.setId(UUID.randomUUID()));
            return list;
        });
        BookingResponse res = bookingService.createBooking(customer, req);

        assertThat(res.getStatus()).isEqualTo(BookingStatus.HOLDING);
        assertThat(res.getTickets()).hasSize(1);
        assertThat(res.getQuotedTotalAmount()).isEqualTo(120_000L);
    }

    @Test
    void createBooking_occupiedSeat_throwsConflict() {
        CreateBookingRequest req = buildRequest(seatA1.getId());
        Ticket occupied = new Ticket();
        occupied.setTripSeat(seatA1);
        occupied.setStatus(TicketStatus.CONFIRMED);

        when(tripRepository.findPublishedTripByIdForUpdate(trip.getId())).thenReturn(Optional.of(trip));
        when(bookingRepository.findExpiredHolds(eq(trip.getId()), eq(BookingStatus.HOLDING), any()))
                .thenReturn(List.of());
        when(tripSeatRepository.findAllByTripIdOrderByRowNoAscColumnNoAsc(trip.getId()))
                .thenReturn(List.of(seatA1));
        when(ticketRepository.findAllByTripIdAndStatuses(eq(trip.getId()), any())).thenReturn(List.of(occupied));

        assertThatThrownBy(() -> bookingService.createBooking(customer, req))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("A1");
    }

    @Test
    void createBooking_duplicateSeatIdsInSameRequest_throwsBadRequest() {
        CreateBookingRequest req = buildRequest(seatA1.getId());
        CreateBookingRequest.PassengerItem dup = new CreateBookingRequest.PassengerItem();
        dup.setSeatId(seatA1.getId());
        dup.setPassengerName("Khach B");
        dup.setPickupAddress("A");
        dup.setDropoffAddress("B");
        req.setPassengers(List.of(req.getPassengers().get(0), dup));

        assertThatThrownBy(() -> bookingService.createBooking(customer, req))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("trùng ghế");
    }

    @Test
    void createBooking_cutoffPassed_throwsConflict() {
        trip.setBookingCutoffAt(OffsetDateTime.now(ZoneOffset.UTC).minusMinutes(10));
        CreateBookingRequest req = buildRequest(seatA1.getId());
        when(tripRepository.findPublishedTripByIdForUpdate(trip.getId())).thenReturn(Optional.of(trip));

        assertThatThrownBy(() -> bookingService.createBooking(customer, req))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("hết thời hạn");
    }

    @Test
    void cancelCustomerBooking_cancelsBookingAndTickets() {
        Booking booking = new Booking();
        booking.setId(UUID.randomUUID());
        booking.setTrip(trip);
        booking.setCustomer(customer);
        booking.setStatus(BookingStatus.CONFIRMED);
        booking.setBookingCode("BK-001");

        Ticket t = new Ticket();
        t.setId(UUID.randomUUID());
        t.setBooking(booking);
        t.setTripSeat(seatA1);
        t.setStatus(TicketStatus.CONFIRMED);
        t.setPassengerTripStatus(PassengerTripStatus.WAITING_PICKUP);
        t.setFareAmount(120_000L);

        when(bookingRepository.findByIdAndCustomerIdForUpdate(booking.getId(), customer.getId()))
                .thenReturn(Optional.of(booking));
        when(ticketRepository.findAllByBookingId(booking.getId())).thenReturn(List.of(t));
        when(bookingRepository.saveAndFlush(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));
        when(ticketRepository.saveAllAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));
        when(ticketCollectionRepository.findAllByTicketIdInWithCollector(any())).thenReturn(List.of());

        CancelBookingRequest cancelReq = new CancelBookingRequest();
        cancelReq.setReason("Doi lich");

        BookingResponse res = bookingService.cancelCustomerBooking(customer, booking.getId(), cancelReq);

        assertThat(res.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(t.getStatus()).isEqualTo(TicketStatus.CANCELLED);
    }

    @Test
    void cancelCustomerBooking_expiredBooking_throwsConflict() {
        Booking booking = new Booking();
        booking.setId(UUID.randomUUID());
        booking.setTrip(trip);
        booking.setCustomer(customer);
        booking.setStatus(BookingStatus.EXPIRED);
        when(bookingRepository.findByIdAndCustomerIdForUpdate(booking.getId(), customer.getId()))
                .thenReturn(Optional.of(booking));
        when(ticketRepository.findAllByBookingId(booking.getId())).thenReturn(List.of());

        assertThatThrownBy(() -> bookingService.cancelCustomerBooking(customer, booking.getId(), new CancelBookingRequest()))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("hết hạn");
    }

    @Test
    void createBooking_contactPhoneOnlyDashes_throwsBadRequest() {
        CreateBookingRequest req = buildRequest(seatA1.getId());
        req.setContactPhone("---");

        assertThatThrownBy(() -> bookingService.createBooking(customer, req))
                .isInstanceOf(ApplicationException.class)
                .hasMessage("Số điện thoại liên hệ không hợp lệ")
                .extracting(ex -> ((ApplicationException) ex).getHttpStatus().value())
                .isEqualTo(400);
    }

    @Test
    void createBooking_contactPhoneWithSpacesOrDots_throwsBadRequestWithPhoneMessage() {
        CreateBookingRequest spaced = buildRequest(seatA1.getId());
        spaced.setContactPhone("0912 345 678");
        assertThatThrownBy(() -> bookingService.createBooking(customer, spaced))
                .isInstanceOf(ApplicationException.class)
                .hasMessage("Số điện thoại liên hệ không hợp lệ")
                .extracting(ex -> ((ApplicationException) ex).getHttpStatus().value())
                .isEqualTo(400);

        CreateBookingRequest dotted = buildRequest(seatA1.getId());
        dotted.setContactPhone("0912.345.678");
        assertThatThrownBy(() -> bookingService.createBooking(customer, dotted))
                .isInstanceOf(ApplicationException.class)
                .hasMessage("Số điện thoại liên hệ không hợp lệ")
                .extracting(ex -> ((ApplicationException) ex).getHttpStatus().value())
                .isEqualTo(400);
    }

    @Test
    void createBooking_contactPhoneTooLong_throwsBadRequest() {
        CreateBookingRequest req = buildRequest(seatA1.getId());
        req.setContactPhone("09123456789012345");

        assertThatThrownBy(() -> bookingService.createBooking(customer, req))
                .isInstanceOf(ApplicationException.class)
                .hasMessage("Số điện thoại liên hệ không hợp lệ")
                .extracting(ex -> ((ApplicationException) ex).getHttpStatus().value())
                .isEqualTo(400);
    }

    @Test
    void createBooking_passengerPhoneGarbage_throwsBadRequest() {
        CreateBookingRequest req = buildRequest(seatA1.getId());
        req.getPassengers().get(0).setPassengerPhone("abc");

        assertThatThrownBy(() -> bookingService.createBooking(customer, req))
                .isInstanceOf(ApplicationException.class)
                .hasMessage("Số điện thoại hành khách không hợp lệ")
                .extracting(ex -> ((ApplicationException) ex).getHttpStatus().value())
                .isEqualTo(400);
    }

    @Test
    void createBooking_validPhoneWithPlusPrefix_isSavedAsIsAndSeatHeld() {
        when(tripRepository.findPublishedTripByIdForUpdate(trip.getId())).thenReturn(Optional.of(trip));
        when(bookingRepository.findExpiredHolds(eq(trip.getId()), eq(BookingStatus.HOLDING), any()))
                .thenReturn(List.of());
        when(tripSeatRepository.findAllByTripIdOrderByRowNoAscColumnNoAsc(trip.getId()))
                .thenReturn(List.of(seatA1));
        when(ticketRepository.findAllByTripIdAndStatuses(eq(trip.getId()), any())).thenReturn(List.of());
        when(farePricingStrategy.calculateSeatFare(trip, seatA1)).thenReturn(120_000L);
        when(bookingRepository.saveAndFlush(any(Booking.class))).thenAnswer(inv -> {
            Booking b = inv.getArgument(0);
            b.setId(UUID.randomUUID());
            return b;
        });
        when(ticketRepository.saveAllAndFlush(any())).thenAnswer(inv -> {
            @SuppressWarnings("unchecked")
            List<Ticket> list = inv.getArgument(0);
            list.forEach(t -> t.setId(UUID.randomUUID()));
            return list;
        });

        CreateBookingRequest req = buildRequest(seatA1.getId());
        req.setContactPhone("+84912345678");
        req.setContactEmail("a@test.vn");

        BookingResponse res = bookingService.createBooking(customer, req);

        assertThat(res.getContactPhone()).isEqualTo("+84912345678");
        assertThat(res.getStatus()).isEqualTo(BookingStatus.HOLDING);
        verify(bookingRepository).saveAndFlush(any(Booking.class));
    }

    @Test
    void confirmBooking_tripAlreadyInProgress_throwsConflict() {
        trip.setStatus(TripStatus.IN_PROGRESS);
        trip.setSalesStatus(TripSalesStatus.CLOSED);
        trip.setActualDepartureAt(OffsetDateTime.now(ZoneOffset.UTC));

        Booking booking = new Booking();
        booking.setId(UUID.randomUUID());
        booking.setTrip(trip);
        booking.setCustomer(customer);
        booking.setStatus(BookingStatus.HOLDING);
        booking.setHoldExpiresAt(OffsetDateTime.now(ZoneOffset.UTC).plusMinutes(4));

        when(bookingRepository.findByIdAndCustomerIdForUpdate(booking.getId(), customer.getId()))
                .thenReturn(Optional.of(booking));
        when(ticketRepository.findAllByBookingId(booking.getId())).thenReturn(List.of());

        assertThatThrownBy(() -> bookingService.confirmBooking(customer, booking.getId()))
                .isInstanceOf(ApplicationException.class)
                .extracting(ex -> ((ApplicationException) ex).getHttpStatus().value())
                .isEqualTo(409);
    }

    @Test
    void cancelCustomerBooking_afterPaymentCollected_throwsConflict() {
        Booking booking = new Booking();
        booking.setId(UUID.randomUUID());
        booking.setTrip(trip);
        booking.setCustomer(customer);
        booking.setStatus(BookingStatus.CONFIRMED);

        Ticket t = new Ticket();
        t.setId(UUID.randomUUID());
        t.setBooking(booking);
        t.setTripSeat(seatA1);
        t.setStatus(TicketStatus.CONFIRMED);
        t.setPassengerTripStatus(PassengerTripStatus.WAITING_PICKUP);

        TicketCollection col = new TicketCollection();
        col.setTicketId(t.getId());
        col.setCollectedAmount(120_000L);

        when(bookingRepository.findByIdAndCustomerIdForUpdate(booking.getId(), customer.getId()))
                .thenReturn(Optional.of(booking));
        when(ticketRepository.findAllByBookingId(booking.getId())).thenReturn(List.of(t));
        when(ticketCollectionRepository.findAllByTicketIdInWithCollector(List.of(t.getId())))
                .thenReturn(List.of(col));

        assertThatThrownBy(() -> bookingService.cancelCustomerBooking(customer, booking.getId(), new CancelBookingRequest()))
                .isInstanceOf(ApplicationException.class)
                .extracting(ex -> ((ApplicationException) ex).getHttpStatus().value())
                .isEqualTo(409);
    }

    @Test
    void cancelCustomerBooking_tripInProgressOrCompleted_throwsConflict() {
        trip.setStatus(TripStatus.IN_PROGRESS);
        Booking booking = new Booking();
        booking.setId(UUID.randomUUID());
        booking.setTrip(trip);
        booking.setCustomer(customer);
        booking.setStatus(BookingStatus.CONFIRMED);

        Ticket t = new Ticket();
        t.setId(UUID.randomUUID());
        t.setBooking(booking);
        t.setTripSeat(seatA1);
        t.setStatus(TicketStatus.CONFIRMED);
        t.setPassengerTripStatus(PassengerTripStatus.PICKED_UP);

        when(bookingRepository.findByIdAndCustomerIdForUpdate(booking.getId(), customer.getId()))
                .thenReturn(Optional.of(booking));
        when(ticketRepository.findAllByBookingId(booking.getId())).thenReturn(List.of(t));
        when(ticketCollectionRepository.findAllByTicketIdInWithCollector(List.of(t.getId()))).thenReturn(List.of());

        assertThatThrownBy(() -> bookingService.cancelCustomerBooking(customer, booking.getId(), new CancelBookingRequest()))
                .isInstanceOf(ApplicationException.class)
                .extracting(ex -> ((ApplicationException) ex).getHttpStatus().value())
                .isEqualTo(409);
    }

    @Test
    void cancelCustomerBooking_reasonExceeds500Chars_throwsBadRequest() {
        CancelBookingRequest req = new CancelBookingRequest();
        req.setReason("x".repeat(501));

        assertThatThrownBy(() -> bookingService.cancelCustomerBooking(customer, UUID.randomUUID(), req))
                .isInstanceOf(ApplicationException.class)
                .extracting(ex -> ((ApplicationException) ex).getHttpStatus().value())
                .isEqualTo(400);
    }

    private CreateBookingRequest buildRequest(UUID seatId) {
        CreateBookingRequest.PassengerItem p = new CreateBookingRequest.PassengerItem();
        p.setSeatId(seatId);
        p.setPassengerName("Khach A");
        p.setPassengerPhone("0911223344");
        p.setPickupAddress("Ben xe My Dinh");
        p.setDropoffAddress("Ben xe Nam Dinh");

        CreateBookingRequest req = new CreateBookingRequest();
        req.setTripId(trip.getId());
        req.setContactName("Khach A");
        req.setContactPhone("0911223344");
        req.setContactEmail("a@test.vn");
        req.setPassengers(List.of(p));
        return req;
    }
}
