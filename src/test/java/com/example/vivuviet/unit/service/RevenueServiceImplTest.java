package com.example.vivuviet.unit.service;

import com.example.vivuviet.dto.response.dashboard.RevenueOverviewResponse;
import com.example.vivuviet.entity.booking.Booking;
import com.example.vivuviet.entity.booking.Ticket;
import com.example.vivuviet.entity.booking.TicketCollection;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.entity.route.Area;
import com.example.vivuviet.entity.route.Route;
import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.exception.ApplicationException;
import com.example.vivuviet.repository.booking.TicketCollectionRepository;
import com.example.vivuviet.repository.booking.TicketRepository;
import com.example.vivuviet.repository.company.BusCompanyRepository;
import com.example.vivuviet.repository.trip.TripRepository;
import com.example.vivuviet.service.dashboard.RevenueServiceImpl;
import com.example.vivuviet.util.Enums.TicketStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RevenueServiceImplTest {

    @Mock private BusCompanyRepository busCompanyRepository;
    @Mock private TripRepository tripRepository;
    @Mock private TicketRepository ticketRepository;
    @Mock private TicketCollectionRepository ticketCollectionRepository;

    @InjectMocks private RevenueServiceImpl revenueService;

    private UUID companyId;
    private BusCompany company;

    @BeforeEach
    void setUp() {
        companyId = UUID.randomUUID();
        company = new BusCompany();
        company.setId(companyId);
        company.setTimezone("Asia/Ho_Chi_Minh");
    }

    @Test
    void getRevenueOverview_fromAfterTo_throwsBadRequest() {
        when(busCompanyRepository.findById(companyId)).thenReturn(Optional.of(company));
        assertThatThrownBy(() -> revenueService.getRevenueOverview(
                companyId, LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 5), null, null))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("Ngày bắt đầu");
    }

    @Test
    void getRevenueOverview_computesTotalsAndRouteBreakdown() {
        when(busCompanyRepository.findById(companyId)).thenReturn(Optional.of(company));

        Area o = new Area(); o.setName("HN");
        Area d = new Area(); d.setName("HP");
        Route r = new Route();
        r.setId(UUID.randomUUID());
        r.setName("HN-HP");
        r.setOriginArea(o);
        r.setDestinationArea(d);

        Trip trip = new Trip();
        trip.setId(UUID.randomUUID());
        trip.setRoute(r);
        trip.setDepartureAt(OffsetDateTime.of(2026, 12, 5, 8, 0, 0, 0, ZoneOffset.ofHours(7)));

        Booking b = new Booking();
        b.setId(UUID.randomUUID());
        b.setTrip(trip);

        Ticket t1 = new Ticket();
        t1.setId(UUID.randomUUID());
        t1.setBooking(b);
        t1.setFareAmount(200_000L);
        t1.setStatus(TicketStatus.CONFIRMED);

        when(tripRepository.findCompanyTrips(any(), any(), any(), any(), any())).thenReturn(List.of(trip));
        when(ticketRepository.findAllForCompanyTripsInRange(any(), any(), any(), any()))
                .thenReturn(List.of(t1))
                .thenReturn(List.of());
        when(ticketCollectionRepository.findAllByTicketIdInWithCollector(List.of(t1.getId()))).thenReturn(List.of());

        RevenueOverviewResponse res = revenueService.getRevenueOverview(
                companyId, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 7), null, null);

        assertThat(res.getReport().getTotalRevenue()).isEqualTo(200_000L);
        assertThat(res.getByRoute()).hasSize(1);
    }

    @Test
    void getRevenueOverview_retainsCollectedRevenueWhenTripOrTicketIsCancelled() {
        when(busCompanyRepository.findById(companyId)).thenReturn(Optional.of(company));

        Area o = new Area(); o.setName("HN");
        Area d = new Area(); d.setName("HP");
        Route r = new Route();
        r.setId(UUID.randomUUID());
        r.setCode("R-01");
        r.setName("HN-HP");
        r.setOriginArea(o);
        r.setDestinationArea(d);

        Trip trip = new Trip();
        trip.setId(UUID.randomUUID());
        trip.setTripCode("TR-CAN");
        trip.setRoute(r);
        trip.setDepartureAt(OffsetDateTime.of(2026, 12, 5, 8, 0, 0, 0, ZoneOffset.ofHours(7)));

        Booking b = new Booking();
        b.setId(UUID.randomUUID());
        b.setTrip(trip);

        Ticket cancelledPaidTicket = new Ticket();
        cancelledPaidTicket.setId(UUID.randomUUID());
        cancelledPaidTicket.setBooking(b);
        cancelledPaidTicket.setFareAmount(220_000L);
        cancelledPaidTicket.setStatus(TicketStatus.CANCELLED);

        TicketCollection collection = new TicketCollection();
        collection.setTicketId(cancelledPaidTicket.getId());
        collection.setTicket(cancelledPaidTicket);
        collection.setCollectedAmount(220_000L);

        when(tripRepository.findCompanyTrips(any(), any(), any(), any(), any())).thenReturn(List.of(trip));
        when(ticketRepository.findAllForCompanyTripsInRange(any(), any(), any(), any()))
                .thenReturn(List.of(cancelledPaidTicket))
                .thenReturn(List.of());
        when(ticketCollectionRepository.findAllByTicketIdInWithCollector(List.of(cancelledPaidTicket.getId())))
                .thenReturn(List.of(collection));

        RevenueOverviewResponse res = revenueService.getRevenueOverview(
                companyId, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 7), null, null);

        assertThat(res.getReport().getAnalytics().getCollectedRevenue()).isEqualTo(220_000L);
        assertThat(res.getReport().getAnalytics().getCollectedTickets()).isEqualTo(1L);
        assertThat(res.getReport().getAnalytics().getCancelledCollectedRevenue()).isEqualTo(220_000L);
        assertThat(res.getReport().getAnalytics().getCancelledCollectedTickets()).isEqualTo(1L);
        assertThat(res.getReconciliation().getTotals().getExpectedRevenue()).isEqualTo(0L);
        assertThat(res.getReconciliation().getTotals().getCollectedRevenue()).isEqualTo(220_000L);
        assertThat(res.getReconciliation().getTotals().getDifference()).isEqualTo(220_000L);
        assertThat(res.getReconciliation().getMismatchedTrips()).isEqualTo(1L);
        assertThat(res.getByRoute()).hasSize(1);
        assertThat(res.getByRoute().get(0).getCollectedRevenue()).isEqualTo(220_000L);
    }

    @Test
    void getRevenueOverview_confirmedCollectedTicket_hasNoCancelledCollectedAmounts() {
        when(busCompanyRepository.findById(companyId)).thenReturn(Optional.of(company));

        Area o = new Area(); o.setName("HN");
        Area d = new Area(); d.setName("HP");
        Route r = new Route();
        r.setId(UUID.randomUUID());
        r.setCode("R-02");
        r.setName("HN-HP");
        r.setOriginArea(o);
        r.setDestinationArea(d);

        Trip trip = new Trip();
        trip.setId(UUID.randomUUID());
        trip.setTripCode("TR-OK");
        trip.setRoute(r);
        trip.setDepartureAt(OffsetDateTime.of(2026, 12, 5, 8, 0, 0, 0, ZoneOffset.ofHours(7)));

        Booking b = new Booking();
        b.setId(UUID.randomUUID());
        b.setTrip(trip);

        Ticket confirmedPaid = new Ticket();
        confirmedPaid.setId(UUID.randomUUID());
        confirmedPaid.setBooking(b);
        confirmedPaid.setFareAmount(180_000L);
        confirmedPaid.setStatus(TicketStatus.CONFIRMED);

        TicketCollection collection = new TicketCollection();
        collection.setTicketId(confirmedPaid.getId());
        collection.setTicket(confirmedPaid);
        collection.setCollectedAmount(180_000L);

        when(tripRepository.findCompanyTrips(any(), any(), any(), any(), any())).thenReturn(List.of(trip));
        when(ticketRepository.findAllForCompanyTripsInRange(any(), any(), any(), any()))
                .thenReturn(List.of(confirmedPaid))
                .thenReturn(List.of());
        when(ticketCollectionRepository.findAllByTicketIdInWithCollector(List.of(confirmedPaid.getId())))
                .thenReturn(List.of(collection));

        RevenueOverviewResponse res = revenueService.getRevenueOverview(
                companyId, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 7), null, null);

        RevenueOverviewResponse.AnalyticsBlock analytics = res.getReport().getAnalytics();
        assertThat(analytics.getCollectedRevenue()).isEqualTo(180_000L);
        assertThat(analytics.getCollectedTickets()).isEqualTo(1L);
        assertThat(analytics.getCancelledCollectedRevenue()).isZero();
        assertThat(analytics.getCancelledCollectedTickets()).isZero();
        assertThat(analytics.getCollectionRate()).isEqualTo(100.0);
    }

    @Test
    void getRevenueOverview_cancelledTicketWithoutCollection_isNotCountedAsCancelledCollected() {
        when(busCompanyRepository.findById(companyId)).thenReturn(Optional.of(company));

        Area o = new Area(); o.setName("HN");
        Area d = new Area(); d.setName("HP");
        Route r = new Route();
        r.setId(UUID.randomUUID());
        r.setCode("R-03");
        r.setName("HN-HP");
        r.setOriginArea(o);
        r.setDestinationArea(d);

        Trip trip = new Trip();
        trip.setId(UUID.randomUUID());
        trip.setTripCode("TR-CAN-NOPAY");
        trip.setRoute(r);
        trip.setDepartureAt(OffsetDateTime.of(2026, 12, 5, 8, 0, 0, 0, ZoneOffset.ofHours(7)));

        Booking b = new Booking();
        b.setId(UUID.randomUUID());
        b.setTrip(trip);

        Ticket cancelledUnpaid = new Ticket();
        cancelledUnpaid.setId(UUID.randomUUID());
        cancelledUnpaid.setBooking(b);
        cancelledUnpaid.setFareAmount(150_000L);
        cancelledUnpaid.setStatus(TicketStatus.CANCELLED);

        when(tripRepository.findCompanyTrips(any(), any(), any(), any(), any())).thenReturn(List.of(trip));
        when(ticketRepository.findAllForCompanyTripsInRange(any(), any(), any(), any()))
                .thenReturn(List.of(cancelledUnpaid))
                .thenReturn(List.of());
        when(ticketCollectionRepository.findAllByTicketIdInWithCollector(List.of(cancelledUnpaid.getId())))
                .thenReturn(List.of());

        RevenueOverviewResponse res = revenueService.getRevenueOverview(
                companyId, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 7), null, null);

        RevenueOverviewResponse.AnalyticsBlock analytics = res.getReport().getAnalytics();
        assertThat(analytics.getCollectedRevenue()).isZero();
        assertThat(analytics.getCancelledCollectedRevenue()).isZero();
        assertThat(analytics.getCancelledCollectedTickets()).isZero();
        assertThat(analytics.getCancelledTickets()).isEqualTo(1L);
    }
}
