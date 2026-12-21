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
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * BE-P04 (AC-06.2.2, BR-07, BR-11): chính sách hết hạn giữ chỗ 5 phút.
 * Kiểm expireHolds tự động giải phóng ghế, biên holdExpiresAt, và việc đơn
 * EXPIRED được commit (noRollbackFor) dù confirm ném Conflict.
 */
@SpringBootTest
@ActiveProfiles("test")
class BookingExpiryPolicyIntegrationTests {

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
        customer = saveUser("Khách EXP");

        BusCompany company = new BusCompany();
        company.setName("EXP Bus " + u);
        company.setSlug("exp-" + u);
        company.setTimezone("Asia/Ho_Chi_Minh");
        company.setStatus(BusCompanyStatus.ACTIVE);
        company = busCompanyRepository.saveAndFlush(company);

        Area origin = area("EXP-A-" + u);
        Area destination = area("EXP-B-" + u);
        Route route = new Route();
        route.setCompany(company);
        route.setCode("R-EXP-" + u);
        route.setName("EXP Route " + u);
        route.setOriginArea(origin);
        route.setDestinationArea(destination);
        route.setDistanceKm(new BigDecimal("80.00"));
        route.setDurationMinutes(120);
        route.setBaseFareAmount(100_000L);
        route.setStatus(RouteStatus.ACTIVE);
        route = routeRepository.saveAndFlush(route);

        Vehicle vehicle = new Vehicle();
        vehicle.setCompany(company);
        vehicle.setPlateNormalized("51B-EXP-" + u);
        vehicle.setVehicleModel("EXP Coach");
        vehicle.setPassengerCapacity(2);
        vehicle.setStatus(VehicleStatus.ACTIVE);
        vehicle = vehicleRepository.saveAndFlush(vehicle);
        SeatLayout layout = new SeatLayout();
        layout.setVehicle(vehicle);
        layout.setName("EXP Layout");
        layout = seatLayoutRepository.saveAndFlush(layout);
        for (int i = 1; i <= 2; i++) {
            SeatLayoutSeat s = new SeatLayoutSeat();
            s.setSeatLayout(layout);
            s.setSeatCode("E" + i);
            s.setRowNo(i);
            s.setColumnNo(1);
            seatLayoutSeatRepository.saveAndFlush(s);
        }

        OffsetDateTime departure = OffsetDateTime.now(ZoneOffset.UTC).plusDays(1);
        trip = new Trip();
        trip.setRoute(route);
        trip.setTripCode("EXP-" + u);
        trip.setFareAmount(100_000L);
        trip.setDepartureAt(departure);
        trip.setExpectedArrivalAt(departure.plusHours(2));
        trip.setBookingCutoffAt(departure.minusMinutes(30));
        trip.setDriverWage(0L);
        trip.setStatus(TripStatus.SCHEDULED);
        trip.setSalesStatus(TripSalesStatus.OPEN);
        trip = tripRepository.saveAndFlush(trip);

        seatA1 = snapshotSeat("E1", 1);
        seatA2 = snapshotSeat("E2", 2);
    }

    @Test
    void newHold_getsFiveMinuteExpiryWindow() {
        BookingResponse created = bookingService.createBooking(customer, request(seatA1));
        Booking booking = bookingRepository.findById(created.getId()).orElseThrow();

        Duration remaining = Duration.between(OffsetDateTime.now(ZoneOffset.UTC), booking.getHoldExpiresAt());
        assertThat(remaining.toSeconds()).isBetween(240L, 300L);
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.HOLDING);
    }

    @Test
    void expiredHoldIsAutoExpiredWhenNewBookingArrivesOnSameSeat() {
        BookingResponse first = bookingService.createBooking(customer, request(seatA1));
        Booking booking = bookingRepository.findById(first.getId()).orElseThrow();
        booking.setHoldExpiresAt(OffsetDateTime.now(ZoneOffset.UTC).minusMinutes(1));
        bookingRepository.saveAndFlush(booking);

        UserAccount other = saveUser("Khách khác EXP");
        BookingResponse second = bookingService.createBooking(other, request(seatA1));

        assertThat(second.getStatus()).isEqualTo(BookingStatus.HOLDING);
        assertThat(bookingRepository.findById(first.getId()).orElseThrow().getStatus()).isEqualTo(BookingStatus.EXPIRED);
        assertThat(ticketRepository.findAllByBookingId(first.getId()))
                .allSatisfy(t -> assertThat(t.getStatus()).isEqualTo(TicketStatus.EXPIRED));
    }

    @Test
    void confirmExactlyAtHoldExpiry_isRejected() {
        BookingResponse created = bookingService.createBooking(customer, request(seatA1));
        Booking booking = bookingRepository.findById(created.getId()).orElseThrow();
        booking.setHoldExpiresAt(OffsetDateTime.now(ZoneOffset.UTC).minusNanos(1));
        bookingRepository.saveAndFlush(booking);

        assertThatThrownBy(() -> bookingService.confirmBooking(customer, created.getId()))
                .isInstanceOf(ApplicationException.class);
        assertThat(bookingRepository.findById(created.getId()).orElseThrow().getStatus()).isEqualTo(BookingStatus.EXPIRED);
    }

    @Test
    void expiredBookingOnOtherSeatDoesNotAffectConfirmationOfFreshHold() {
        BookingResponse expired = bookingService.createBooking(customer, request(seatA1));
        Booking stale = bookingRepository.findById(expired.getId()).orElseThrow();
        stale.setHoldExpiresAt(OffsetDateTime.now(ZoneOffset.UTC).minusMinutes(3));
        bookingRepository.saveAndFlush(stale);

        BookingResponse fresh = bookingService.createBooking(customer, request(seatA2));
        BookingResponse confirmed = bookingService.confirmBooking(customer, fresh.getId());

        assertThat(confirmed.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(bookingRepository.findById(fresh.getId()).orElseThrow().getStatus()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void expiredBookingCannotBeConfirmedEvenAfterManualStatusHolding() {
        BookingResponse created = bookingService.createBooking(customer, request(seatA1));
        Booking booking = bookingRepository.findById(created.getId()).orElseThrow();
        booking.setHoldExpiresAt(OffsetDateTime.now(ZoneOffset.UTC).plusMinutes(5));
        booking.setStatus(BookingStatus.CONFIRMED);
        bookingRepository.saveAndFlush(booking);

        BookingResponse again = bookingService.confirmBooking(customer, created.getId());
        assertThat(again.getStatus()).isEqualTo(BookingStatus.CONFIRMED);

        Booking reverted = bookingRepository.findById(created.getId()).orElseThrow();
        reverted.setStatus(BookingStatus.HOLDING);
        reverted.setHoldExpiresAt(OffsetDateTime.now(ZoneOffset.UTC).minusMinutes(1));
        bookingRepository.saveAndFlush(reverted);

        assertThatThrownBy(() -> bookingService.confirmBooking(customer, created.getId()))
                .isInstanceOf(ApplicationException.class);
        assertThat(bookingRepository.findById(created.getId()).orElseThrow().getStatus()).isEqualTo(BookingStatus.EXPIRED);
    }

    private CreateBookingRequest request(TripSeat seat) {
        CreateBookingRequest request = new CreateBookingRequest();
        request.setTripId(trip.getId());
        request.setContactName("Khách EXP");
        request.setContactPhone("0912345678");
        CreateBookingRequest.PassengerItem item = new CreateBookingRequest.PassengerItem();
        item.setSeatId(seat.getId());
        item.setPassengerName("Hành khách EXP");
        item.setPickupAddress("Bến xe A");
        item.setDropoffAddress("Bến xe B");
        request.setPassengers(List.of(item));
        return request;
    }

    private TripSeat snapshotSeat(String code, int row) {
        TripSeat seat = new TripSeat();
        seat.setTrip(trip);
        seat.setSeatCode(code);
        seat.setRowNo(row);
        seat.setColumnNo(1);
        return tripSeatRepository.saveAndFlush(seat);
    }

    private UserAccount saveUser(String name) {
        UserAccount user = new UserAccount();
        user.setFullName(name);
        user.setEmail("exp-" + unique() + "@a.test");
        user.setPhone("095" + UUID.randomUUID().toString().replaceAll("[^0-9]", "3").substring(0, 7));
        user.setPasswordHash(passwordEncoder.encode("Password123!"));
        user.setAccountStatus(UserAccountStatus.ACTIVE);
        return userRepository.saveAndFlush(user);
    }

    private Area area(String code) {
        Area area = new Area();
        area.setCode(code);
        area.setName("Khu vực " + code);
        area.setAreaType("CITY");
        area.setStatus(AreaStatus.ACTIVE);
        return areaRepository.saveAndFlush(area);
    }

    private String unique() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}
