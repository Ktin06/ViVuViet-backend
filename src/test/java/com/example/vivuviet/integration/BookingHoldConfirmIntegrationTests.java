package com.example.vivuviet.integration;

import com.example.vivuviet.dto.request.booking.CreateBookingRequest;
import com.example.vivuviet.dto.response.booking.BookingResponse;
import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.booking.Booking;
import com.example.vivuviet.entity.booking.TripSeat;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.entity.company.CompanyMember;
import com.example.vivuviet.entity.company.CompanyMemberRole;
import com.example.vivuviet.entity.route.Area;
import com.example.vivuviet.entity.route.Route;
import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.entity.vehicle.SeatLayout;
import com.example.vivuviet.entity.vehicle.SeatLayoutSeat;
import com.example.vivuviet.entity.vehicle.Vehicle;
import com.example.vivuviet.exception.ApplicationException;
import com.example.vivuviet.repository.auth.UserRepository;
import com.example.vivuviet.repository.booking.BookingRepository;
import com.example.vivuviet.repository.booking.TicketRepository;
import com.example.vivuviet.repository.booking.TripSeatRepository;
import com.example.vivuviet.repository.company.BusCompanyRepository;
import com.example.vivuviet.repository.company.CompanyMemberRepository;
import com.example.vivuviet.repository.company.CompanyMemberRoleRepository;
import com.example.vivuviet.repository.route.AreaRepository;
import com.example.vivuviet.repository.route.RouteRepository;
import com.example.vivuviet.repository.trip.TripRepository;
import com.example.vivuviet.repository.vehicle.SeatLayoutRepository;
import com.example.vivuviet.repository.vehicle.SeatLayoutSeatRepository;
import com.example.vivuviet.repository.vehicle.VehicleRepository;
import com.example.vivuviet.service.booking.BookingService;
import com.example.vivuviet.util.Enums.AreaStatus;
import com.example.vivuviet.util.Enums.BookingStatus;
import com.example.vivuviet.util.Enums.BusCompanyStatus;
import com.example.vivuviet.util.Enums.CompanyMemberRoleType;
import com.example.vivuviet.util.Enums.CompanyMemberStatus;
import com.example.vivuviet.util.Enums.RouteStatus;
import com.example.vivuviet.util.Enums.TicketStatus;
import com.example.vivuviet.util.Enums.TripSalesStatus;
import com.example.vivuviet.util.Enums.TripStatus;
import com.example.vivuviet.util.Enums.UserAccountStatus;
import com.example.vivuviet.util.Enums.VehicleStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * BE-P04 (F-05, AC-06.2.2, AC-07.1.2): 10 case theo 06-ke-hoach-test.md §3.4.
 * Gọi trực tiếp BookingService trên DB H2 của profile test; mỗi case kiểm trạng
 * thái DB sau khi thao tác, không chỉ kiểm HTTP status.
 */
@SpringBootTest
@ActiveProfiles("test")
class BookingHoldConfirmIntegrationTests {

    @Autowired private BookingService bookingService;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private UserRepository userRepository;
    @Autowired private BusCompanyRepository busCompanyRepository;
    @Autowired private CompanyMemberRepository companyMemberRepository;
    @Autowired private CompanyMemberRoleRepository companyMemberRoleRepository;
    @Autowired private AreaRepository areaRepository;
    @Autowired private RouteRepository routeRepository;
    @Autowired private VehicleRepository vehicleRepository;
    @Autowired private SeatLayoutRepository seatLayoutRepository;
    @Autowired private SeatLayoutSeatRepository seatLayoutSeatRepository;
    @Autowired private TripRepository tripRepository;
    @Autowired private TripSeatRepository tripSeatRepository;
    @Autowired private BookingRepository bookingRepository;
    @Autowired private TicketRepository ticketRepository;

    private UserAccount customer;
    private Trip trip;
    private TripSeat seatA1;
    private TripSeat seatA2;

    @BeforeEach
    void setUp() {
        String u = unique();
        String digits = digits();

        customer = saveUser("Khách P04", "0901" + digits);

        BusCompany company = new BusCompany();
        company.setName("P04 Bus " + u);
        company.setSlug("p04-" + u);
        company.setTimezone("Asia/Ho_Chi_Minh");
        company.setStatus(BusCompanyStatus.ACTIVE);
        company = busCompanyRepository.saveAndFlush(company);

        UserAccount admin = saveUser("Admin P04", "0902" + digits);
        addRole(company, admin, CompanyMemberRoleType.COMPANY_ADMIN);

        Area origin = area("P04A-" + u, "Hà Nội");
        Area destination = area("P04B-" + u, "Ninh Bình");
        Route route = new Route();
        route.setCompany(company);
        route.setCode("R-P04-" + u);
        route.setName("HN-NB " + u);
        route.setOriginArea(origin);
        route.setDestinationArea(destination);
        route.setDistanceKm(new BigDecimal("100.00"));
        route.setDurationMinutes(150);
        route.setBaseFareAmount(120_000L);
        route.setStatus(RouteStatus.ACTIVE);
        route = routeRepository.saveAndFlush(route);

        Vehicle vehicle = new Vehicle();
        vehicle.setCompany(company);
        vehicle.setPlateNormalized("51B-P04-" + u);
        vehicle.setVehicleModel("P04 Coach");
        vehicle.setPassengerCapacity(2);
        vehicle.setStatus(VehicleStatus.ACTIVE);
        vehicle = vehicleRepository.saveAndFlush(vehicle);
        SeatLayout layout = new SeatLayout();
        layout.setVehicle(vehicle);
        layout.setName("P04 Layout");
        layout = seatLayoutRepository.saveAndFlush(layout);
        for (int i = 1; i <= 2; i++) {
            SeatLayoutSeat s = new SeatLayoutSeat();
            s.setSeatLayout(layout);
            s.setSeatCode("A" + i);
            s.setRowNo(i);
            s.setColumnNo(1);
            seatLayoutSeatRepository.saveAndFlush(s);
        }

        OffsetDateTime departure = OffsetDateTime.now(ZoneOffset.UTC).plusDays(1);
        trip = new Trip();
        trip.setRoute(route);
        trip.setTripCode("P04-" + u);
        trip.setFareAmount(120_000L);
        trip.setDepartureAt(departure);
        trip.setExpectedArrivalAt(departure.plusHours(3));
        trip.setBookingCutoffAt(departure.minusMinutes(30));
        trip.setDriverWage(0L);
        trip.setStatus(TripStatus.SCHEDULED);
        trip.setSalesStatus(TripSalesStatus.OPEN);
        trip = tripRepository.saveAndFlush(trip);

        seatA1 = snapshotSeat(trip, "A1", 1);
        seatA2 = snapshotSeat(trip, "A2", 2);
    }

    @Test
    void confirmWithinHoldWindow_becomesConfirmed() {
        BookingResponse created = bookingService.createBooking(customer, request(seatA1));

        BookingResponse confirmed = bookingService.confirmBooking(customer, created.getId());

        assertThat(confirmed.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(confirmed.getTickets()).allSatisfy(t -> assertThat(t.getStatus()).isEqualTo(TicketStatus.CONFIRMED));
        assertThat(bookingRepository.findById(created.getId()).orElseThrow().getConfirmedAt()).isNotNull();
    }

    @Test
    void confirmTwice_isIdempotentAndKeepsData() {
        BookingResponse created = bookingService.createBooking(customer, request(seatA1));
        BookingResponse first = bookingService.confirmBooking(customer, created.getId());
        OffsetDateTime firstConfirmedAt = bookingRepository.findById(created.getId()).orElseThrow().getConfirmedAt();

        BookingResponse second = bookingService.confirmBooking(customer, created.getId());

        assertThat(second.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(bookingRepository.findById(created.getId()).orElseThrow().getConfirmedAt()).isEqualTo(firstConfirmedAt);
        assertThat(second.getTickets()).hasSameSizeAs(first.getTickets());
        assertThat(ticketRepository.findAllByBookingId(created.getId())).hasSize(1);
    }

    @Test
    void confirmAfterHoldExpired_returnsConflictAndReleasesSeat() {
        BookingResponse created = bookingService.createBooking(customer, request(seatA1));
        Booking booking = bookingRepository.findById(created.getId()).orElseThrow();
        booking.setHoldExpiresAt(OffsetDateTime.now(ZoneOffset.UTC).minusSeconds(5));
        bookingRepository.saveAndFlush(booking);

        assertThatThrownBy(() -> bookingService.confirmBooking(customer, created.getId()))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("5 phút");

        assertThat(bookingRepository.findById(created.getId()).orElseThrow().getStatus()).isEqualTo(BookingStatus.EXPIRED);
        assertThat(ticketRepository.findAllByBookingId(created.getId()))
                .allSatisfy(t -> assertThat(t.getStatus()).isEqualTo(TicketStatus.EXPIRED));

        BookingResponse rebooked = bookingService.createBooking(customer, request(seatA1));
        assertThat(rebooked.getStatus()).isEqualTo(BookingStatus.HOLDING);
    }

    @Test
    void confirmAfterTripDeparted_returnsConflictAndKeepsData() {
        BookingResponse created = bookingService.createBooking(customer, request(seatA1));
        trip.setActualDepartureAt(OffsetDateTime.now(ZoneOffset.UTC));
        trip.setStatus(TripStatus.IN_PROGRESS);
        trip.setSalesStatus(TripSalesStatus.CLOSED);
        tripRepository.saveAndFlush(trip);

        assertThatThrownBy(() -> bookingService.confirmBooking(customer, created.getId()))
                .isInstanceOf(ApplicationException.class);

        assertThat(bookingRepository.findById(created.getId()).orElseThrow().getStatus()).isEqualTo(BookingStatus.HOLDING);
        assertThat(ticketRepository.findAllByBookingId(created.getId()))
                .allSatisfy(t -> assertThat(t.getStatus()).isEqualTo(TicketStatus.HOLDING));
    }

    @Test
    void confirmWhenTripCancelled_returnsConflict() {
        BookingResponse created = bookingService.createBooking(customer, request(seatA1));
        trip.setStatus(TripStatus.CANCELLED);
        trip.setSalesStatus(TripSalesStatus.CLOSED);
        trip.setCancelledAt(OffsetDateTime.now(ZoneOffset.UTC));
        trip.setCancellationReason("Nhà xe hủy");
        tripRepository.saveAndFlush(trip);

        assertThatThrownBy(() -> bookingService.confirmBooking(customer, created.getId()))
                .isInstanceOf(ApplicationException.class);
        assertThat(bookingRepository.findById(created.getId()).orElseThrow().getStatus()).isEqualTo(BookingStatus.HOLDING);
    }

    @Test
    void confirmWhenBookingExpired_returnsConflict() {
        BookingResponse created = bookingService.createBooking(customer, request(seatA2));
        Booking booking = bookingRepository.findById(created.getId()).orElseThrow();
        booking.setStatus(BookingStatus.EXPIRED);
        bookingRepository.saveAndFlush(booking);

        assertThatThrownBy(() -> bookingService.confirmBooking(customer, created.getId()))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("hết hạn");
    }

    @Test
    void cancelTicketAfterPickup_returnsConflict() {
        BookingResponse created = confirmedBooking(seatA1);
        var ticket = ticketRepository.findAllByBookingId(created.getId()).get(0);
        ticket.setPassengerTripStatus(com.example.vivuviet.util.Enums.PassengerTripStatus.PICKED_UP);
        ticketRepository.saveAndFlush(ticket);

        assertThatThrownBy(() -> bookingService.cancelCustomerBooking(customer, created.getId(), null))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("lên xe");
        assertThat(bookingRepository.findById(created.getId()).orElseThrow().getStatus()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void cancelTicketAfterDropoff_returnsConflict() {
        BookingResponse created = confirmedBooking(seatA1);
        var ticket = ticketRepository.findAllByBookingId(created.getId()).get(0);
        ticket.setPassengerTripStatus(com.example.vivuviet.util.Enums.PassengerTripStatus.DROPPED_OFF);
        ticketRepository.saveAndFlush(ticket);

        assertThatThrownBy(() -> bookingService.cancelCustomerBooking(customer, created.getId(), null))
                .isInstanceOf(ApplicationException.class);
        assertThat(ticketRepository.findAllByBookingId(created.getId()).get(0).getStatus()).isEqualTo(TicketStatus.CONFIRMED);
    }

    @Test
    void cancelWhenTripCompletedOrInProgress_returnsConflict() {
        BookingResponse first = confirmedBooking(seatA1);
        BookingResponse second = confirmedBooking(seatA2);
        trip.setStatus(TripStatus.COMPLETED);
        trip.setSalesStatus(TripSalesStatus.CLOSED);
        trip.setActualDepartureAt(OffsetDateTime.now(ZoneOffset.UTC).minusHours(2));
        trip.setActualArrivalAt(OffsetDateTime.now(ZoneOffset.UTC));
        tripRepository.saveAndFlush(trip);

        assertThatThrownBy(() -> bookingService.cancelCustomerBooking(customer, first.getId(), null))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("xuất bến");
        assertThat(bookingRepository.findById(first.getId()).orElseThrow().getStatus()).isEqualTo(BookingStatus.CONFIRMED);

        trip.setStatus(TripStatus.IN_PROGRESS);
        trip.setActualArrivalAt(null);
        tripRepository.saveAndFlush(trip);
        assertThatThrownBy(() -> bookingService.cancelCustomerBooking(customer, second.getId(), null))
                .isInstanceOf(ApplicationException.class);
    }

    @Test
    void cancelTwice_isIdempotentAndKeepsCancelledAt() {
        BookingResponse created = bookingService.createBooking(customer, request(seatA1));
        BookingResponse first = bookingService.cancelCustomerBooking(customer, created.getId(),
                cancelRequest("Đổi kế hoạch"));
        OffsetDateTime firstCancelledAt = bookingRepository.findById(created.getId()).orElseThrow().getCancelledAt();

        BookingResponse second = bookingService.cancelCustomerBooking(customer, created.getId(),
                cancelRequest("Hủy lại"));

        assertThat(first.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(second.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        Booking reloaded = bookingRepository.findById(created.getId()).orElseThrow();
        assertThat(reloaded.getCancelledAt()).isEqualTo(firstCancelledAt);
        assertThat(reloaded.getCancellationReason()).isEqualTo("Đổi kế hoạch");

        BookingResponse rebooked = bookingService.createBooking(customer, request(seatA1));
        assertThat(rebooked.getStatus()).isEqualTo(BookingStatus.HOLDING);
    }

    @Test
    void doubleBookingSameSeat_secondRequestGetsConflictAndSeatStaysWithFirst() {
        BookingResponse created = bookingService.createBooking(customer, request(seatA1));
        UserAccount other = saveUser("Khách khác P04", "0904" + digits());

        assertThatThrownBy(() -> bookingService.createBooking(other, request(seatA1)))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("Ghế");

        assertThat(bookingRepository.findById(created.getId()).orElseThrow().getStatus()).isEqualTo(BookingStatus.HOLDING);
    }

    private BookingResponse confirmedBooking(TripSeat seat) {
        BookingResponse created = bookingService.createBooking(customer, request(seat));
        return bookingService.confirmBooking(customer, created.getId());
    }

    private CreateBookingRequest request(TripSeat seat) {
        CreateBookingRequest request = new CreateBookingRequest();
        request.setTripId(trip.getId());
        request.setContactName("Khách P04");
        request.setContactPhone("0912345678");
        CreateBookingRequest.PassengerItem item = new CreateBookingRequest.PassengerItem();
        item.setSeatId(seat.getId());
        item.setPassengerName("Hành khách P04");
        item.setPickupAddress("Bến xe Mỹ Đình");
        item.setDropoffAddress("Bến xe Ninh Bình");
        request.setPassengers(List.of(item));
        return request;
    }

    private com.example.vivuviet.dto.request.booking.CancelBookingRequest cancelRequest(String reason) {
        var request = new com.example.vivuviet.dto.request.booking.CancelBookingRequest();
        request.setReason(reason);
        return request;
    }

    private TripSeat snapshotSeat(Trip t, String code, int row) {
        TripSeat seat = new TripSeat();
        seat.setTrip(t);
        seat.setSeatCode(code);
        seat.setRowNo(row);
        seat.setColumnNo(1);
        return tripSeatRepository.saveAndFlush(seat);
    }

    private UserAccount saveUser(String name, String phone) {
        UserAccount user = new UserAccount();
        user.setFullName(name);
        user.setEmail("p04-" + unique() + "@a.test");
        user.setPhone(phone);
        user.setPasswordHash(passwordEncoder.encode("Password123!"));
        user.setAccountStatus(UserAccountStatus.ACTIVE);
        return userRepository.saveAndFlush(user);
    }

    private void addRole(BusCompany company, UserAccount user, CompanyMemberRoleType role) {
        CompanyMember member = new CompanyMember();
        member.setCompany(company);
        member.setUser(user);
        member.setStatus(CompanyMemberStatus.ACTIVE);
        member.setJoinedAt(OffsetDateTime.now(ZoneOffset.UTC));
        member = companyMemberRepository.saveAndFlush(member);
        companyMemberRoleRepository.saveAndFlush(new CompanyMemberRole(member, role));
    }

    private Area area(String code, String name) {
        Area area = new Area();
        area.setCode(code);
        area.setName(name);
        area.setAreaType("CITY");
        area.setStatus(AreaStatus.ACTIVE);
        return areaRepository.saveAndFlush(area);
    }

    private String unique() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private String digits() {
        return UUID.randomUUID().toString().replaceAll("[^0-9]", "4").substring(0, 7);
    }
}
