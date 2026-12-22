package com.example.vivuviet.integration;

import com.example.vivuviet.dto.response.trip.TripResponse;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.entity.route.Area;
import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.service.trip.TripService;
import com.example.vivuviet.util.Enums.BookingStatus;
import com.example.vivuviet.util.Enums.TicketStatus;
import com.example.vivuviet.util.Enums.TripSalesStatus;
import com.example.vivuviet.util.Enums.TripStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

/** AC-59.2: giữ chỗ quá 5 phút thì ghế phải khả dụng lại, kể cả khi chưa ai mở chi tiết chuyến. */
class PostgresExpiredHoldSeatCountTests extends AbstractPostgresIntegrationTest {

    @Autowired private TripService tripService;

    private BusCompany company;
    private Area origin;
    private Area destination;
    private Trip trip;
    private LocalDate day;

    @BeforeEach
    void setUp() {
        company = saveCompany("Hold");
        origin = saveArea("Đi");
        destination = saveArea("Đến");
        OffsetDateTime departure = OffsetDateTime.now(ZoneOffset.UTC).plusDays(3);
        day = departure.atZoneSameInstant(ZoneId.of("Asia/Ho_Chi_Minh")).toLocalDate();
        trip = saveTrip(saveRoute(company, origin, destination), "HOLD-" + uniqueSuffix(),
                departure, TripStatus.SCHEDULED, TripSalesStatus.OPEN);
    }

    @Test
    void expiredHold_isNotCountedAsOccupied() {
        occupySeat(BookingStatus.HOLDING, TicketStatus.HOLDING, -1);
        assertThat(search().getAvailableSeats()).isEqualTo(1);
        assertThat(adminList().getAvailableSeats()).isEqualTo(1);
        assertThat(adminList().getSeatSummary().getHeldSeats()).isZero();
    }

    @Test
    void activeHold_isStillCountedAsOccupied() {
        occupySeat(BookingStatus.HOLDING, TicketStatus.HOLDING, 4);
        assertThat(search().getAvailableSeats()).isZero();
        assertThat(adminList().getSeatSummary().getHeldSeats()).isEqualTo(1);
    }

    @Test
    void confirmedTicketWithOldHoldTime_isStillCountedAsOccupied() {
        occupySeat(BookingStatus.CONFIRMED, TicketStatus.CONFIRMED, -60);
        assertThat(search().getAvailableSeats()).isZero();
        assertThat(adminList().getSeatSummary().getConfirmedSeats()).isEqualTo(1);
    }

    @Test
    void expiredHold_isNotCountedInAdminTripDetail() {
        occupySeat(BookingStatus.HOLDING, TicketStatus.HOLDING, -1);
        var detail = tripService.getCompanyTripDetail(company.getId(), trip.getId());
        assertThat(detail.getTrip().getAvailableSeats()).isEqualTo(1);
        assertThat(detail.getSeats().getHeldSeats()).isZero();
        assertThat(detail.getActiveTicketCount()).isZero();
    }

    private void occupySeat(BookingStatus bookingStatus, TicketStatus ticketStatus, int expiresInMinutes) {
        var seat = snapshotSeats(trip, saveVehicle(company, 1, "A1"), "A1").get(0);
        var booking = saveBooking(trip, saveUser("Khách"), bookingStatus,
                OffsetDateTime.now(ZoneOffset.UTC).plusMinutes(expiresInMinutes));
        saveTicket(booking, seat, ticketStatus, 120_000L);
    }

    private TripResponse search() {
        return tripService.searchPublicTrips(origin.getId(), destination.getId(), day).get(0);
    }

    private TripResponse adminList() {
        return tripService.listCompanyTrips(company.getId(), day, null, null, null).get(0);
    }
}
