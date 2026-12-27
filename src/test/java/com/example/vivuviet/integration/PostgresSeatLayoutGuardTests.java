package com.example.vivuviet.integration;

import com.example.vivuviet.dto.request.vehicle.ConfigureVehicleSeatsRequest;
import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.booking.TripSeat;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.entity.route.Route;
import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.entity.vehicle.SeatLayoutSeat;
import com.example.vivuviet.entity.vehicle.Vehicle;
import com.example.vivuviet.exception.ApplicationException;
import com.example.vivuviet.service.vehicle.VehicleService;
import com.example.vivuviet.util.Enums.BookingStatus;
import com.example.vivuviet.util.Enums.TicketStatus;
import com.example.vivuviet.util.Enums.TripSalesStatus;
import com.example.vivuviet.util.Enums.TripStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

/** DR 08: xe đang phục vụ chuyến đã mở bán thì không được đổi sơ đồ ghế, nếu không sẽ bán quá số ghế thật. */
class PostgresSeatLayoutGuardTests extends AbstractPostgresIntegrationTest {

    private static final String[] EIGHT = {"A1", "A2", "A3", "A4", "A5", "A6", "A7", "A8"};
    private static final String[] FOUR = {"A1", "A2", "A3", "A4"};
    private static final String[] TWELVE = {
            "A1", "A2", "A3", "A4", "A5", "A6", "A7", "A8", "A9", "A10", "A11", "A12"};

    @Autowired private VehicleService vehicleService;

    private BusCompany company;
    private UserAccount admin;
    private Route route;
    private Vehicle vehicle;

    @BeforeEach
    void setUp() {
        company = saveCompany("Ghế");
        admin = saveUser("Admin");
        route = saveRoute(company, saveArea("Đi"), saveArea("Đến"));
        vehicle = saveVehicle(company, EIGHT.length, EIGHT);
    }

    @Test
    void publishedTripWithSoldTickets_rejectsSmallerLayout() {
        Trip trip = tripWithVehicle(TripStatus.SCHEDULED, TripSalesStatus.OPEN);
        sellSeats(trip, 5);

        assertRejected(FOUR, trip);
    }

    @Test
    void publishedTripWithoutTicket_rejectsSmallerLayout() {
        Trip trip = tripWithVehicle(TripStatus.SCHEDULED, TripSalesStatus.OPEN);

        assertRejected(FOUR, trip);
    }

    @Test
    void publishedTrip_rejectsLargerLayout() {
        Trip trip = tripWithVehicle(TripStatus.SCHEDULED, TripSalesStatus.OPEN);

        assertRejected(TWELVE, trip);
    }

    @Test
    void runningTrip_rejectsSmallerLayout() {
        Trip trip = tripWithVehicle(TripStatus.IN_PROGRESS, TripSalesStatus.CLOSED);

        assertRejected(FOUR, trip);
    }

    /** Đối chứng: chuyến nháp chép lại sơ đồ lúc mở bán, chuyến đã xong hoặc đã hủy không bán vé nữa. */
    @ParameterizedTest
    @EnumSource(value = TripStatus.class, names = {"DRAFT", "COMPLETED", "CANCELLED"})
    void tripNotOnSale_stillAllowsNewLayout(TripStatus status) {
        tripWithVehicle(status, TripSalesStatus.CLOSED);

        vehicleService.configureSeats(company.getId(), vehicle.getId(), layout("Sơ đồ mới", FOUR));

        assertVehicleHasSeats(FOUR);
    }

    /** Đối chứng: gửi lại sơ đồ y hệt (chỉ đổi tên) không ảnh hưởng ghế đã bán. */
    @Test
    void publishedTrip_stillAllowsIdenticalLayout() {
        Trip trip = tripWithVehicle(TripStatus.SCHEDULED, TripSalesStatus.OPEN);
        sellSeats(trip, 5);

        var saved = vehicleService.configureSeats(company.getId(), vehicle.getId(), layout("Tên mới", EIGHT));

        assertThat(saved.getName()).isEqualTo("Tên mới");
        assertVehicleHasSeats(EIGHT);
    }

    /** Đối chứng: chuyến đang bán của xe khác không ảnh hưởng xe này. */
    @Test
    void publishedTripOfAnotherVehicle_doesNotBlock() {
        Vehicle other = saveVehicle(company, EIGHT.length, EIGHT);
        Trip trip = saveTrip(route, "VC-" + uniqueSuffix(), departure(),
                TripStatus.SCHEDULED, TripSalesStatus.OPEN);
        assignVehicle(trip, other, admin);

        vehicleService.configureSeats(company.getId(), vehicle.getId(), layout("Sơ đồ mới", FOUR));

        assertVehicleHasSeats(FOUR);
    }

    private void assertRejected(String[] newSeats, Trip trip) {
        Throwable error = catchThrowable(() -> vehicleService.configureSeats(
                company.getId(), vehicle.getId(), layout("Sơ đồ mới", newSeats)));

        assertThat(error)
                .as("đổi sơ đồ từ 8 còn %d ghế khi chuyến %s đang dùng xe", newSeats.length, trip.getStatus())
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining(trip.getTripCode());
        assertThat(((ApplicationException) error).getHttpStatus()).isEqualTo(HttpStatus.CONFLICT);
        assertVehicleHasSeats(EIGHT);
    }

    private void assertVehicleHasSeats(String... codes) {
        assertThat(vehicleRepository.findById(vehicle.getId()).orElseThrow().getPassengerCapacity())
                .isEqualTo(codes.length);
        var layout = seatLayoutRepository.findByVehicleId(vehicle.getId()).orElseThrow();
        assertThat(seatLayoutSeatRepository.findAllBySeatLayoutIdOrderByRowNoAscColumnNoAsc(layout.getId()))
                .extracting(SeatLayoutSeat::getSeatCode)
                .containsExactly(codes);
    }

    private Trip tripWithVehicle(TripStatus status, TripSalesStatus salesStatus) {
        boolean cancelled = status == TripStatus.CANCELLED;
        Trip trip = saveTrip(route, "VC-" + uniqueSuffix(), departure(),
                cancelled ? TripStatus.SCHEDULED : status, salesStatus);
        if (cancelled) {
            trip.setStatus(TripStatus.CANCELLED);
            trip.setCancelledAt(OffsetDateTime.now(ZoneOffset.UTC));
            trip.setCancellationReason("Hủy để kiểm thử");
            trip = tripRepository.saveAndFlush(trip);
        }
        assignVehicle(trip, vehicle, admin);
        return trip;
    }

    private void sellSeats(Trip trip, int count) {
        List<TripSeat> seats = snapshotSeats(trip, vehicle, EIGHT);
        for (TripSeat seat : seats.subList(0, count)) {
            var booking = saveBooking(trip, saveUser("Khách"), BookingStatus.CONFIRMED,
                    OffsetDateTime.now(ZoneOffset.UTC).minusMinutes(10));
            saveTicket(booking, seat, TicketStatus.CONFIRMED, 120_000L);
        }
    }

    private OffsetDateTime departure() {
        return OffsetDateTime.now(ZoneOffset.UTC).plusDays(3);
    }

    /** saveVehicle xếp ghế ở cột 1, hàng tăng dần; giữ đúng cách xếp đó để so được sơ đồ y hệt. */
    private ConfigureVehicleSeatsRequest layout(String name, String... codes) {
        List<ConfigureVehicleSeatsRequest.SeatItem> items = new ArrayList<>();
        Arrays.stream(codes).forEach(code -> {
            var item = new ConfigureVehicleSeatsRequest.SeatItem();
            item.setSeatCode(code);
            item.setRowNo(items.size() + 1);
            item.setColumnNo(1);
            items.add(item);
        });
        var request = new ConfigureVehicleSeatsRequest();
        request.setLayoutName(name);
        request.setSeats(items);
        return request;
    }
}
