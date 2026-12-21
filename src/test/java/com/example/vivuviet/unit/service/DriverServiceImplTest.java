package com.example.vivuviet.unit.service;

import com.example.vivuviet.dto.request.driver.*;
import com.example.vivuviet.dto.response.driver.CompanyDriverResponse;
import com.example.vivuviet.dto.response.driver.DriverTripResponse;
import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.booking.Booking;
import com.example.vivuviet.entity.booking.Ticket;
import com.example.vivuviet.entity.booking.TicketCollection;
import com.example.vivuviet.entity.booking.TripSeat;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.entity.company.CompanyMember;
import com.example.vivuviet.entity.company.DriverProfile;
import com.example.vivuviet.entity.route.Area;
import com.example.vivuviet.entity.route.Route;
import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.entity.trip.TripDriverAssignment;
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
import com.example.vivuviet.service.driver.CompanyDriverServiceImpl;
import com.example.vivuviet.service.driver.DriverServiceImpl;
import com.example.vivuviet.service.vehicle.VehicleServiceImpl;
import com.example.vivuviet.util.Enums.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DriverServiceImplTest {

    @Mock private DriverProfileRepository driverProfileRepository;
    @Mock private TripDriverAssignmentRepository driverAssignmentRepository;
    @Mock private TripVehicleAssignmentRepository vehicleAssignmentRepository;
    @Mock private TripRepository tripRepository;
    @Mock private TicketRepository ticketRepository;
    @Mock private TicketCollectionRepository ticketCollectionRepository;
    @Mock private TripIncidentRepository tripIncidentRepository;
    @Mock private VehicleDocumentRepository vehicleDocumentRepository;
    @Mock private SeatLayoutRepository seatLayoutRepository;
    @Mock private SeatLayoutSeatRepository seatLayoutSeatRepository;
    @Mock private CompanyDriverServiceImpl companyDriverService;
    @Mock private VehicleServiceImpl vehicleService;
    @Mock private ApplicationEventPublisher eventPublisher;

    @InjectMocks private DriverServiceImpl driverService;

    private UserAccount user;
    private DriverProfile profile;
    private Trip trip;
    private TripDriverAssignment assignment;

    @BeforeEach
    void setUp() {
        user = new UserAccount();
        user.setId(UUID.randomUUID());
        user.setFullName("Tai Xe");

        BusCompany company = new BusCompany();
        company.setId(UUID.randomUUID());
        company.setTimezone("Asia/Ho_Chi_Minh");

        CompanyMember member = new CompanyMember();
        member.setId(UUID.randomUUID());
        member.setCompany(company);
        member.setUser(user);
        member.setStatus(CompanyMemberStatus.ACTIVE);

        profile = new DriverProfile();
        profile.setId(UUID.randomUUID());
        profile.setMembership(member);
        profile.setStatus(DriverProfileStatus.ACTIVE);

        Area o = new Area(); o.setName("HN");
        Area d = new Area(); d.setName("HP");
        Route route = new Route();
        route.setId(UUID.randomUUID());
        route.setCompany(company);
        route.setOriginArea(o);
        route.setDestinationArea(d);

        trip = new Trip();
        trip.setId(UUID.randomUUID());
        trip.setRoute(route);
        trip.setTripCode("TRIP-D1");
        trip.setFareAmount(150_000L);
        trip.setCurrency("VND");
        trip.setStatus(TripStatus.SCHEDULED);
        trip.setDepartureAt(OffsetDateTime.now(ZoneOffset.UTC).plusHours(3));
        trip.setExpectedArrivalAt(OffsetDateTime.now(ZoneOffset.UTC).plusHours(5));

        assignment = new TripDriverAssignment();
        assignment.setId(UUID.randomUUID());
        assignment.setTrip(trip);
        assignment.setDriverProfile(profile);
        assignment.setDutyRole(DriverDutyRole.PRIMARY);
        assignment.setAssignmentStatus(DriverAssignmentStatus.ASSIGNED);
    }

    @Test
    void updateMyDriverProfile_editingLicenseFields_throwsForbidden() {
        UpdateDriverProfileRequest req = new UpdateDriverProfileRequest();
        req.setLicenseNumber("NEW-123");
        when(driverProfileRepository.findActiveByUserId(user.getId())).thenReturn(Optional.of(profile));

        assertThatThrownBy(() -> driverService.updateMyDriverProfile(user, req))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("giấy phép lái xe");
    }

    @Test
    void updateMyDriverProfile_employeeCode_updatesSuccessfully() {
        UpdateDriverProfileRequest req = new UpdateDriverProfileRequest();
        req.setEmployeeCode(" TX-88 ");
        when(driverProfileRepository.findActiveByUserId(user.getId())).thenReturn(Optional.of(profile));
        when(companyDriverService.toDriverResponse(profile, 0L))
                .thenReturn(CompanyDriverResponse.builder().employeeCode("TX-88").build());

        CompanyDriverResponse res = driverService.updateMyDriverProfile(user, req);
        assertThat(res.getEmployeeCode()).isEqualTo("TX-88");
        assertThat(profile.getEmployeeCode()).isEqualTo("TX-88");
    }

    @Test
    void listMyDriverTrips_BUG011_fromAfterTo_throwsBadRequest() {
        assertThatThrownBy(() -> driverService.listMyDriverTrips(
                user, LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 1), null))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("Ngày bắt đầu");
    }

    @Test
    void acceptTrip_updatesAssignmentToAcceptedAndPublishesEvent() {
        when(driverProfileRepository.findActiveByUserId(user.getId())).thenReturn(Optional.of(profile));
        when(driverAssignmentRepository.findActiveForDriverAndTrip(profile.getId(), trip.getId()))
                .thenReturn(Optional.of(assignment));
        when(driverAssignmentRepository.saveAndFlush(any())).thenReturn(assignment);
        when(vehicleAssignmentRepository.findActiveByTripId(trip.getId())).thenReturn(Optional.empty());
        when(ticketRepository.findAllByTripIdAndStatuses(trip.getId(), List.of(TicketStatus.CONFIRMED)))
                .thenReturn(List.of());
        when(tripIncidentRepository.findAllByTripIdOrderByOpenedAtDesc(trip.getId())).thenReturn(List.of());

        DriverTripResponse res = driverService.acceptTrip(user, trip.getId());
        assertThat(res.getAssignmentStatus()).isEqualTo("ACCEPTED");
        verify(eventPublisher).publishEvent(any(Object.class));
    }

    @Test
    void updateTripStatus_startWithoutAccepting_throwsConflict() {
        UpdateTripStatusRequest req = new UpdateTripStatusRequest();
        req.setStatus(TripStatus.IN_PROGRESS);

        when(driverProfileRepository.findActiveByUserId(user.getId())).thenReturn(Optional.of(profile));
        when(driverAssignmentRepository.findActiveForDriverAndTrip(profile.getId(), trip.getId()))
                .thenReturn(Optional.of(assignment));

        assertThatThrownBy(() -> driverService.updateTripStatus(user, trip.getId(), req))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("xác nhận");
    }

    @Test
    void collectPayment_validTicket_recordsCollection() {
        assignment.setAssignmentStatus(DriverAssignmentStatus.ACCEPTED);
        Booking booking = new Booking();
        booking.setId(UUID.randomUUID());
        booking.setTrip(trip);
        booking.setStatus(BookingStatus.CONFIRMED);

        TripSeat seat = new TripSeat();
        seat.setId(UUID.randomUUID());
        seat.setSeatCode("A1");
        seat.setRowNo(1);
        seat.setColumnNo(1);

        Ticket ticket = new Ticket();
        ticket.setId(UUID.randomUUID());
        ticket.setBooking(booking);
        ticket.setTripSeat(seat);
        ticket.setFareAmount(150_000L);
        ticket.setStatus(TicketStatus.CONFIRMED);
        ticket.setPassengerTripStatus(PassengerTripStatus.PICKED_UP);

        CollectPaymentRequest req = new CollectPaymentRequest();
        req.setCollectedAmount(150_000L);

        when(driverProfileRepository.findActiveByUserId(user.getId())).thenReturn(Optional.of(profile));
        when(driverAssignmentRepository.findActiveForDriverAndTrip(profile.getId(), trip.getId()))
                .thenReturn(Optional.of(assignment));
        when(ticketRepository.findByIdAndTripIdForUpdate(ticket.getId(), trip.getId())).thenReturn(Optional.of(ticket));
        when(ticketCollectionRepository.findById(ticket.getId())).thenReturn(Optional.empty());
        when(ticketCollectionRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        var res = driverService.collectPayment(user, trip.getId(), ticket.getId(), req);
        assertThat(res.getCollectedAmount()).isEqualTo(150_000L);
        assertThat(res.getPaymentCollected()).isTrue();
    }

    private Ticket confirmedTicket(long fare) {
        assignment.setAssignmentStatus(DriverAssignmentStatus.ACCEPTED);
        Booking booking = new Booking();
        booking.setId(UUID.randomUUID());
        booking.setTrip(trip);
        booking.setStatus(BookingStatus.CONFIRMED);

        TripSeat seat = new TripSeat();
        seat.setId(UUID.randomUUID());
        seat.setSeatCode("A1");
        seat.setRowNo(1);
        seat.setColumnNo(1);

        Ticket ticket = new Ticket();
        ticket.setId(UUID.randomUUID());
        ticket.setBooking(booking);
        ticket.setTripSeat(seat);
        ticket.setFareAmount(fare);
        ticket.setStatus(TicketStatus.CONFIRMED);
        ticket.setPassengerTripStatus(PassengerTripStatus.PICKED_UP);

        when(driverProfileRepository.findActiveByUserId(user.getId())).thenReturn(Optional.of(profile));
        when(driverAssignmentRepository.findActiveForDriverAndTrip(profile.getId(), trip.getId()))
                .thenReturn(Optional.of(assignment));
        return ticket;
    }

    private TicketCollection existingCollection(Ticket ticket, long amount) {
        TicketCollection col = new TicketCollection();
        col.setTicket(ticket);
        col.setTicketId(ticket.getId());
        col.setCollectedAmount(amount);
        col.setCollectedBy(user);
        col.setCollectedAt(OffsetDateTime.now(ZoneOffset.UTC));
        return col;
    }

    @Test
    void collectPayment_exactFare_createsCollection() {
        Ticket ticket = confirmedTicket(220_000L);
        CollectPaymentRequest req = new CollectPaymentRequest();
        req.setCollectedAmount(220_000L);

        when(ticketRepository.findByIdAndTripIdForUpdate(ticket.getId(), trip.getId())).thenReturn(Optional.of(ticket));
        when(ticketCollectionRepository.findById(ticket.getId())).thenReturn(Optional.empty());
        when(ticketCollectionRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        var res = driverService.collectPayment(user, trip.getId(), ticket.getId(), req);

        assertThat(res.getCollectedAmount()).isEqualTo(220_000L);
        assertThat(res.getPaymentCollected()).isTrue();
        verify(ticketCollectionRepository).saveAndFlush(any(TicketCollection.class));
    }

    @Test
    void collectPayment_amountDiffersFromFare_throwsConflictAndCreatesNothing() {
        Ticket ticket = confirmedTicket(220_000L);
        CollectPaymentRequest req = new CollectPaymentRequest();
        req.setCollectedAmount(1_000L);

        when(ticketRepository.findByIdAndTripIdForUpdate(ticket.getId(), trip.getId())).thenReturn(Optional.of(ticket));

        assertThatThrownBy(() -> driverService.collectPayment(user, trip.getId(), ticket.getId(), req))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("Số tiền thu phải bằng giá vé 220000đ");
        verify(ticketCollectionRepository, never()).saveAndFlush(any());
        verify(ticketCollectionRepository, never()).findById(any());
    }

    @Test
    void collectPayment_alreadyCollectedSameAmount_isIdempotentWithSameId() {
        Ticket ticket = confirmedTicket(220_000L);
        TicketCollection existing = existingCollection(ticket, 220_000L);
        CollectPaymentRequest req = new CollectPaymentRequest();
        req.setCollectedAmount(220_000L);

        when(ticketRepository.findByIdAndTripIdForUpdate(ticket.getId(), trip.getId())).thenReturn(Optional.of(ticket));
        when(ticketCollectionRepository.findById(ticket.getId())).thenReturn(Optional.of(existing));

        var res = driverService.collectPayment(user, trip.getId(), ticket.getId(), req);

        assertThat(res.getId()).isEqualTo(ticket.getId());
        assertThat(res.getCollectedAmount()).isEqualTo(220_000L);
        verify(ticketCollectionRepository, never()).saveAndFlush(any());
    }

    @Test
    void collectPayment_alreadyCollectedDifferentAmount_throwsConflict() {
        Ticket ticket = confirmedTicket(220_000L);
        TicketCollection existing = existingCollection(ticket, 200_000L);
        CollectPaymentRequest req = new CollectPaymentRequest();
        req.setCollectedAmount(220_000L);

        when(ticketRepository.findByIdAndTripIdForUpdate(ticket.getId(), trip.getId())).thenReturn(Optional.of(ticket));
        when(ticketCollectionRepository.findById(ticket.getId())).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> driverService.collectPayment(user, trip.getId(), ticket.getId(), req))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("200000đ trước đó");
        verify(ticketCollectionRepository, never()).saveAndFlush(any());
    }

    @Test
    void collectPayment_ticketNotConfirmed_throwsConflict() {
        for (TicketStatus status : List.of(TicketStatus.HOLDING, TicketStatus.CANCELLED, TicketStatus.EXPIRED)) {
            Ticket ticket = confirmedTicket(220_000L);
            ticket.setStatus(status);
            CollectPaymentRequest req = new CollectPaymentRequest();
            req.setCollectedAmount(220_000L);
            when(ticketRepository.findByIdAndTripIdForUpdate(ticket.getId(), trip.getId()))
                    .thenReturn(Optional.of(ticket));

            assertThatThrownBy(() -> driverService.collectPayment(user, trip.getId(), ticket.getId(), req))
                    .isInstanceOf(ApplicationException.class)
                    .hasMessageContaining("vé đã xác nhận");
        }
        verify(ticketCollectionRepository, never()).saveAndFlush(any());
    }

    @Test
    void collectPayment_zeroOrNegativeAmount_rejectedByValidation() {
        jakarta.validation.Validator validator = jakarta.validation.Validation.buildDefaultValidatorFactory().getValidator();
        for (long bad : new long[]{0L, -1L}) {
            CollectPaymentRequest req = new CollectPaymentRequest();
            req.setCollectedAmount(bad);
            assertThat(validator.validate(req)).isNotEmpty();
        }
    }

    @Test
    void collectPayment_unexpectedDataIntegrityViolation_mappedToConflict() {
        Ticket ticket = confirmedTicket(220_000L);
        CollectPaymentRequest req = new CollectPaymentRequest();
        req.setCollectedAmount(220_000L);

        when(ticketRepository.findByIdAndTripIdForUpdate(ticket.getId(), trip.getId())).thenReturn(Optional.of(ticket));
        when(ticketCollectionRepository.findById(ticket.getId())).thenReturn(Optional.empty());
        when(ticketCollectionRepository.saveAndFlush(any()))
                .thenThrow(new DataIntegrityViolationException("duplicate key value violates unique constraint"));

        ApplicationException ex = catchThrowableOfType(
                () -> driverService.collectPayment(user, trip.getId(), ticket.getId(), req),
                ApplicationException.class);
        assertThat(ex).isNotNull();
        assertThat(ex.getHttpStatus()).isEqualTo(org.springframework.http.HttpStatus.CONFLICT);
    }

    @Test
    void getMyDriverVehicle_noRecentAssignments_returnsEmptyOverview() {
        when(driverProfileRepository.findActiveByUserId(user.getId())).thenReturn(Optional.of(profile));
        when(driverAssignmentRepository.findRecentTripsByDriverProfileId(eq(profile.getId()), any(Pageable.class)))
                .thenReturn(Page.empty());

        var res = driverService.getMyDriverVehicle(user);
        assertThat(res.getVehicle()).isNull();
        assertThat(res.getRecentTrips()).isEmpty();
    }
}
