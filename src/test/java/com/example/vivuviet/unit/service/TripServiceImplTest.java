package com.example.vivuviet.unit.service;

import com.example.vivuviet.dto.request.trip.CancelTripRequest;
import com.example.vivuviet.dto.request.trip.CreateTripRequest;
import com.example.vivuviet.dto.request.trip.UpdateTripRequest;
import com.example.vivuviet.dto.response.trip.TripResponse;
import com.example.vivuviet.dto.response.trip.TripSeatResponse;
import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.booking.Booking;
import com.example.vivuviet.entity.booking.Ticket;
import com.example.vivuviet.entity.booking.TripSeat;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.entity.company.CompanyMember;
import com.example.vivuviet.entity.company.DriverProfile;
import com.example.vivuviet.entity.route.Area;
import com.example.vivuviet.entity.route.Route;
import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.entity.trip.TripDriverAssignment;
import com.example.vivuviet.entity.trip.TripVehicleAssignment;
import com.example.vivuviet.entity.vehicle.SeatLayout;
import com.example.vivuviet.entity.vehicle.SeatLayoutSeat;
import com.example.vivuviet.entity.vehicle.Vehicle;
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
import com.example.vivuviet.service.trip.impl.TripServiceImpl;
import com.example.vivuviet.util.Enums.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDate;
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
class TripServiceImplTest {

    @Mock private BusCompanyRepository busCompanyRepository;
    @Mock private RouteRepository routeRepository;
    @Mock private TripRepository tripRepository;
    @Mock private TripVehicleAssignmentRepository vehicleAssignmentRepository;
    @Mock private TripDriverAssignmentRepository driverAssignmentRepository;
    @Mock private TripHistoryEventRepository historyEventRepository;
    @Mock private TripIncidentRepository tripIncidentRepository;
    @Mock private VehicleRepository vehicleRepository;
    @Mock private SeatLayoutRepository seatLayoutRepository;
    @Mock private SeatLayoutSeatRepository seatLayoutSeatRepository;
    @Mock private DriverProfileRepository driverProfileRepository;
    @Mock private TripSeatRepository tripSeatRepository;
    @Mock private BookingRepository bookingRepository;
    @Mock private TicketRepository ticketRepository;
    @Mock private TicketCollectionRepository ticketCollectionRepository;
    @Mock private ApplicationEventPublisher eventPublisher;

    private TripServiceImpl tripService;
    private UUID companyId;
    private BusCompany company;
    private Route route;
    private Trip trip;
    private UserAccount actor;

    @BeforeEach
    void setUp() {
        tripService = new TripServiceImpl(
                busCompanyRepository, routeRepository, tripRepository,
                vehicleAssignmentRepository, driverAssignmentRepository, historyEventRepository,
                tripIncidentRepository, vehicleRepository, seatLayoutRepository, seatLayoutSeatRepository,
                driverProfileRepository, tripSeatRepository, bookingRepository, ticketRepository,
                ticketCollectionRepository, tripIncidentRepository, eventPublisher
        );

        companyId = UUID.randomUUID();
        company = new BusCompany();
        company.setId(companyId);
        company.setName("ViVu");
        company.setTimezone("Asia/Ho_Chi_Minh");
        company.setStatus(BusCompanyStatus.ACTIVE);

        Area origin = new Area();
        origin.setId(UUID.randomUUID());
        origin.setName("Hà Nội");
        Area dest = new Area();
        dest.setId(UUID.randomUUID());
        dest.setName("Hải Phòng");

        route = new Route();
        route.setId(UUID.randomUUID());
        route.setCompany(company);
        route.setCode("HN-HP");
        route.setName("Hà Nội - Hải Phòng");
        route.setOriginArea(origin);
        route.setDestinationArea(dest);
        route.setStatus(RouteStatus.ACTIVE);

        actor = new UserAccount();
        actor.setId(UUID.randomUUID());
        actor.setFullName("Admin");

        trip = new Trip();
        trip.setId(UUID.randomUUID());
        trip.setRoute(route);
        trip.setTripCode("TRIP-001");
        trip.setFareAmount(150_000L);
        trip.setCurrency("VND");
        trip.setDepartureAt(OffsetDateTime.now(ZoneOffset.UTC).plusDays(2));
        trip.setExpectedArrivalAt(OffsetDateTime.now(ZoneOffset.UTC).plusDays(2).plusHours(2));
        trip.setBookingCutoffAt(OffsetDateTime.now(ZoneOffset.UTC).plusDays(2).minusHours(1));
        trip.setStatus(TripStatus.DRAFT);
        trip.setSalesStatus(TripSalesStatus.CLOSED);
    }

    @Test
    void createTrip_validRequest_savesDraftTripAndPublishesEvent() {
        CreateTripRequest req = new CreateTripRequest();
        req.setRouteId(route.getId());
        req.setTripCode(" trip-002 ");
        req.setDepartureAt(OffsetDateTime.now(ZoneOffset.UTC).plusDays(3));
        req.setExpectedArrivalAt(OffsetDateTime.now(ZoneOffset.UTC).plusDays(3).plusHours(2));
        req.setBookingCutoffAt(OffsetDateTime.now(ZoneOffset.UTC).plusDays(3).minusMinutes(30));
        req.setFareAmount(200_000L);
        req.setDriverWage(500_000L);

        when(busCompanyRepository.findByIdAndStatus(companyId, BusCompanyStatus.ACTIVE)).thenReturn(Optional.of(company));
        when(routeRepository.findByIdAndCompanyIdWithAreas(route.getId(), companyId)).thenReturn(Optional.of(route));
        when(tripRepository.existsByCompanyAndTripCode(companyId, "TRIP-002")).thenReturn(false);
        when(tripRepository.saveAndFlush(any(Trip.class))).thenAnswer(inv -> {
            Trip t = inv.getArgument(0);
            t.setId(UUID.randomUUID());
            return t;
        });

        TripResponse res = tripService.createTrip(companyId, req, actor);

        assertThat(res.getTripCode()).isEqualTo("TRIP-002");
        assertThat(res.getStatus()).isEqualTo(TripStatus.DRAFT);
        verify(eventPublisher).publishEvent(any(Object.class));
    }

    @Test
    void createTrip_arrivalBeforeDeparture_throwsBadRequest() {
        CreateTripRequest req = new CreateTripRequest();
        req.setRouteId(route.getId());
        req.setTripCode("TRIP-BAD");
        req.setDepartureAt(OffsetDateTime.now(ZoneOffset.UTC).plusDays(2));
        req.setExpectedArrivalAt(OffsetDateTime.now(ZoneOffset.UTC).plusDays(1));
        req.setFareAmount(100_000L);

        when(busCompanyRepository.findByIdAndStatus(companyId, BusCompanyStatus.ACTIVE)).thenReturn(Optional.of(company));
        when(routeRepository.findByIdAndCompanyIdWithAreas(route.getId(), companyId)).thenReturn(Optional.of(route));

        assertThatThrownBy(() -> tripService.createTrip(companyId, req, actor))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("sau giờ khởi hành");
    }

    @Test
    void publishTrip_withoutActiveVehicleAssignment_throwsBadRequest() {
        when(busCompanyRepository.findByIdAndStatus(companyId, BusCompanyStatus.ACTIVE)).thenReturn(Optional.of(company));
        when(tripRepository.findByIdAndCompanyIdForUpdate(trip.getId(), companyId)).thenReturn(Optional.of(trip));
        when(vehicleAssignmentRepository.findActiveByTripId(trip.getId())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> tripService.publishTrip(companyId, trip.getId(), actor))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("xe");
    }

    @Test
    void publishTrip_withVehicleAndSeats_setsScheduledAndOpensSales() {
        Vehicle v = new Vehicle();
        v.setId(UUID.randomUUID());
        v.setPlateNormalized("29B12345");
        v.setPassengerCapacity(1);
        v.setStatus(VehicleStatus.ACTIVE);
        TripVehicleAssignment va = new TripVehicleAssignment();
        va.setTrip(trip);
        va.setVehicle(v);

        CompanyMember cm = new CompanyMember();
        cm.setUser(actor);
        DriverProfile dp = new DriverProfile();
        dp.setId(UUID.randomUUID());
        dp.setMembership(cm);
        TripDriverAssignment da = new TripDriverAssignment();
        da.setDriverProfile(dp);

        SeatLayout layout = new SeatLayout();
        layout.setId(UUID.randomUUID());
        SeatLayoutSeat s1 = new SeatLayoutSeat();
        s1.setSeatCode("A1");
        s1.setRowNo(1);
        s1.setColumnNo(1);

        when(busCompanyRepository.findByIdAndStatus(companyId, BusCompanyStatus.ACTIVE)).thenReturn(Optional.of(company));
        when(tripRepository.findByIdAndCompanyIdForUpdate(trip.getId(), companyId)).thenReturn(Optional.of(trip));
        when(vehicleAssignmentRepository.findActiveByTripId(trip.getId())).thenReturn(Optional.of(va));
        when(driverAssignmentRepository.findActiveByTripIdAndDutyRole(trip.getId(), DriverDutyRole.PRIMARY))
                .thenReturn(Optional.of(da));
        when(vehicleRepository.findByIdAndCompanyIdForUpdate(v.getId(), companyId)).thenReturn(Optional.of(v));
        when(seatLayoutRepository.findByVehicleId(v.getId())).thenReturn(Optional.of(layout));
        when(seatLayoutSeatRepository.findAllBySeatLayoutIdOrderByRowNoAscColumnNoAsc(layout.getId()))
                .thenReturn(List.of(s1));
        when(tripSeatRepository.findAllByTripIdOrderByRowNoAscColumnNoAsc(trip.getId())).thenReturn(List.of());
        when(tripRepository.saveAndFlush(any(Trip.class))).thenAnswer(inv -> inv.getArgument(0));
        when(tripSeatRepository.countByTripId(trip.getId())).thenReturn(1L);

        TripResponse res = tripService.publishTrip(companyId, trip.getId(), actor);

        assertThat(res.getStatus()).isEqualTo(TripStatus.SCHEDULED);
        assertThat(res.getSalesStatus()).isEqualTo(TripSalesStatus.OPEN);
        verify(tripSeatRepository).saveAllAndFlush(any());
    }

    @Test
    void deleteTrip_scheduledTrip_throwsConflict() {
        trip.setStatus(TripStatus.SCHEDULED);
        when(busCompanyRepository.findByIdAndStatus(companyId, BusCompanyStatus.ACTIVE)).thenReturn(Optional.of(company));
        when(tripRepository.findByIdAndCompanyIdForUpdate(trip.getId(), companyId)).thenReturn(Optional.of(trip));

        assertThatThrownBy(() -> tripService.deleteTrip(companyId, trip.getId()))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("nháp");
    }

    @Test
    void cancelTrip_cancelsTripAndActiveBookings() {
        trip.setStatus(TripStatus.SCHEDULED);
        Booking b = new Booking();
        b.setId(UUID.randomUUID());
        b.setTrip(trip);
        b.setStatus(BookingStatus.CONFIRMED);

        CancelTripRequest req = new CancelTripRequest();
        req.setReason("Thời tiết xấu");

        when(busCompanyRepository.findByIdAndStatus(companyId, BusCompanyStatus.ACTIVE)).thenReturn(Optional.of(company));
        when(tripRepository.findByIdAndCompanyIdForUpdate(trip.getId(), companyId)).thenReturn(Optional.of(trip));
        when(bookingRepository.findAllByTripIdForUpdate(trip.getId())).thenReturn(List.of(b));
        when(ticketRepository.findAllByBookingIds(List.of(b.getId()))).thenReturn(List.of());
        when(tripRepository.saveAndFlush(any(Trip.class))).thenAnswer(inv -> inv.getArgument(0));
        when(tripSeatRepository.countByTripId(trip.getId())).thenReturn(0L);

        TripResponse res = tripService.cancelTrip(companyId, trip.getId(), req, actor);

        assertThat(res.getStatus()).isEqualTo(TripStatus.CANCELLED);
        assertThat(b.getStatus()).isEqualTo(BookingStatus.CANCELLED);
    }

    @Test
    void searchPublicTrips_callsRepositoryWithScheduledOpen() {
        UUID oId = UUID.randomUUID();
        UUID dId = UUID.randomUUID();
        when(tripRepository.searchPublicTrips(
                eq(TripStatus.SCHEDULED), eq(TripSalesStatus.OPEN), eq(oId), eq(dId), any(), any(), any()))
                .thenReturn(List.of());

        List<TripResponse> res = tripService.searchPublicTrips(oId, dId, LocalDate.now().plusDays(1));
        assertThat(res).isEmpty();
    }

    @Test
    void getPublicTripSeats_nonPublishedTrip_throwsNotFound() {
        when(tripRepository.findPublishedTripById(trip.getId())).thenReturn(Optional.empty());
        assertThatThrownBy(() -> tripService.getPublicTripSeats(trip.getId()))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("Không tìm thấy");
    }

    @Test
    void getPublicTripSeats_publishedTrip_marksOccupiedSeatUnavailable() {
        trip.setStatus(TripStatus.SCHEDULED);
        trip.setSalesStatus(TripSalesStatus.OPEN);
        TripSeat seat1 = new TripSeat();
        seat1.setId(UUID.randomUUID());
        seat1.setSeatCode("A1");
        seat1.setRowNo(1);
        seat1.setColumnNo(1);

        Ticket activeTicket = new Ticket();
        activeTicket.setTripSeat(seat1);
        activeTicket.setStatus(TicketStatus.CONFIRMED);

        when(tripRepository.findPublishedTripById(trip.getId())).thenReturn(Optional.of(trip));
        when(bookingRepository.findExpiredHolds(eq(trip.getId()), eq(BookingStatus.HOLDING), any())).thenReturn(List.of());
        when(tripSeatRepository.findAllByTripIdOrderByRowNoAscColumnNoAsc(trip.getId())).thenReturn(List.of(seat1));
        when(ticketRepository.findAllByTripIdAndStatuses(eq(trip.getId()), any())).thenReturn(List.of(activeTicket));

        List<TripSeatResponse> seats = tripService.getPublicTripSeats(trip.getId());

        assertThat(seats).hasSize(1);
        assertThat(seats.get(0).isAvailable()).isFalse();
    }

    @Test
    void updateTrip_updatesFareWhenDraft() {
        UpdateTripRequest req = new UpdateTripRequest();
        req.setFareAmount(180_000L);
        when(busCompanyRepository.findByIdAndStatus(companyId, BusCompanyStatus.ACTIVE)).thenReturn(Optional.of(company));
        when(tripRepository.findByIdAndCompanyIdForUpdate(trip.getId(), companyId)).thenReturn(Optional.of(trip));
        when(tripRepository.saveAndFlush(any(Trip.class))).thenAnswer(inv -> inv.getArgument(0));

        TripResponse res = tripService.updateTrip(companyId, trip.getId(), req);
        assertThat(res.getBaseFareAmount()).isEqualTo(180_000L);
    }

    @Test
    void publishTrip_overlappingVehicleSchedule_throwsConflict() {
        Vehicle v = new Vehicle();
        v.setId(UUID.randomUUID());
        v.setPassengerCapacity(4);
        v.setStatus(VehicleStatus.ACTIVE);
        TripVehicleAssignment va = new TripVehicleAssignment();
        va.setTrip(trip);
        va.setVehicle(v);

        DriverProfile dp = new DriverProfile();
        dp.setId(UUID.randomUUID());
        TripDriverAssignment da = new TripDriverAssignment();
        da.setDriverProfile(dp);

        when(busCompanyRepository.findByIdAndStatus(companyId, BusCompanyStatus.ACTIVE)).thenReturn(Optional.of(company));
        when(tripRepository.findByIdAndCompanyIdForUpdate(trip.getId(), companyId)).thenReturn(Optional.of(trip));
        when(vehicleAssignmentRepository.findActiveByTripId(trip.getId())).thenReturn(Optional.of(va));
        when(driverAssignmentRepository.findActiveByTripIdAndDutyRole(trip.getId(), DriverDutyRole.PRIMARY))
                .thenReturn(Optional.of(da));
        when(vehicleRepository.findByIdAndCompanyIdForUpdate(v.getId(), companyId)).thenReturn(Optional.of(v));
        when(vehicleAssignmentRepository.hasVehicleTimeConflict(
                eq(v.getId()), eq(VehicleAssignmentStatus.ACTIVE), eq(trip.getId()), any(), any()))
                .thenReturn(true);

        assertThatThrownBy(() -> tripService.publishTrip(companyId, trip.getId(), actor))
                .isInstanceOf(ApplicationException.class)
                .extracting(ex -> ((ApplicationException) ex).getHttpStatus().value())
                .isEqualTo(409);
    }

    @Test
    void updateTrip_assignedDraftShiftedIntoOverlap_throwsConflict() {
        Vehicle v = new Vehicle();
        v.setId(UUID.randomUUID());
        TripVehicleAssignment va = new TripVehicleAssignment();
        va.setTrip(trip);
        va.setVehicle(v);

        UpdateTripRequest req = new UpdateTripRequest();
        req.setDepartureAt(trip.getDepartureAt().plusHours(1));

        when(busCompanyRepository.findByIdAndStatus(companyId, BusCompanyStatus.ACTIVE)).thenReturn(Optional.of(company));
        when(tripRepository.findByIdAndCompanyIdForUpdate(trip.getId(), companyId)).thenReturn(Optional.of(trip));
        when(vehicleAssignmentRepository.findActiveByTripId(trip.getId())).thenReturn(Optional.of(va));
        when(vehicleAssignmentRepository.hasVehicleTimeConflict(
                eq(v.getId()), eq(VehicleAssignmentStatus.ACTIVE), eq(trip.getId()), any(), any()))
                .thenReturn(true);

        assertThatThrownBy(() -> tripService.updateTrip(companyId, trip.getId(), req))
                .isInstanceOf(ApplicationException.class)
                .extracting(ex -> ((ApplicationException) ex).getHttpStatus().value())
                .isEqualTo(409);
    }

    @Test
    void cancelTrip_nullOrBlankReason_throwsBadRequest() {
        assertThatThrownBy(() -> tripService.cancelTrip(companyId, trip.getId(), null, actor))
                .isInstanceOf(ApplicationException.class)
                .extracting(ex -> ((ApplicationException) ex).getHttpStatus().value())
                .isEqualTo(400);

        CancelTripRequest blank = new CancelTripRequest();
        blank.setReason("   ");
        assertThatThrownBy(() -> tripService.cancelTrip(companyId, trip.getId(), blank, actor))
                .isInstanceOf(ApplicationException.class)
                .extracting(ex -> ((ApplicationException) ex).getHttpStatus().value())
                .isEqualTo(400);
    }

    @Test
    void publishTrip_idempotentOnScheduledTripWithBookedSeats_returnsActualAvailableSeats() {
        trip.setStatus(TripStatus.SCHEDULED);
        trip.setSalesStatus(TripSalesStatus.OPEN);

        TicketRepository.TripTicketStatusCountProjection confirmedCount =
                new TicketRepository.TripTicketStatusCountProjection() {
                    @Override public UUID getTripId() { return trip.getId(); }
                    @Override public TicketStatus getStatus() { return TicketStatus.CONFIRMED; }
                    @Override public long getTicketCount() { return 2L; }
                };

        when(busCompanyRepository.findByIdAndStatus(companyId, BusCompanyStatus.ACTIVE)).thenReturn(Optional.of(company));
        when(tripRepository.findByIdAndCompanyIdForUpdate(trip.getId(), companyId)).thenReturn(Optional.of(trip));
        when(bookingRepository.findExpiredHolds(eq(trip.getId()), eq(BookingStatus.HOLDING), any())).thenReturn(List.of());
        when(tripSeatRepository.countByTripId(trip.getId())).thenReturn(4L);
        when(ticketRepository.countActiveByTripIds(List.of(trip.getId()))).thenReturn(List.of(confirmedCount));

        TripResponse res = tripService.publishTrip(companyId, trip.getId(), actor);

        assertThat(res.getTotalSeats()).isEqualTo(4);
        assertThat(res.getAvailableSeats()).isEqualTo(2);
        assertThat(res.getSeatSummary().getConfirmedSeats()).isEqualTo(2);
        assertThat(res.getSeatSummary().getAvailableSeats()).isEqualTo(2);
    }

    @Test
    void getPublicTrip_omitsInternalDriverWage() {
        trip.setStatus(TripStatus.SCHEDULED);
        trip.setSalesStatus(TripSalesStatus.OPEN);
        trip.setDriverWage(400_000L);

        when(tripRepository.findPublishedTripById(trip.getId())).thenReturn(Optional.of(trip));
        when(bookingRepository.findExpiredHolds(eq(trip.getId()), eq(BookingStatus.HOLDING), any())).thenReturn(List.of());
        when(tripSeatRepository.findAllByTripIdOrderByRowNoAscColumnNoAsc(trip.getId())).thenReturn(List.of());
        when(ticketRepository.findAllByTripIdAndStatuses(eq(trip.getId()), any())).thenReturn(List.of());

        TripResponse res = tripService.getPublicTrip(trip.getId(), false);
        assertThat(res.getDriverWage()).isNull();
    }
}
