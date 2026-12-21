package com.example.vivuviet.integration;

import com.example.vivuviet.dto.request.booking.CreateBookingRequest;
import com.example.vivuviet.dto.response.booking.BookingResponse;
import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.booking.TripSeat;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.util.Enums.CompanyMemberRoleType;
import com.example.vivuviet.entity.company.DriverProfile;
import com.example.vivuviet.entity.route.Area;
import com.example.vivuviet.entity.route.Route;
import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.entity.vehicle.Vehicle;
import com.example.vivuviet.exception.ApplicationException;
import com.example.vivuviet.service.booking.BookingService;
import com.example.vivuviet.util.Enums.TripSalesStatus;
import com.example.vivuviet.util.Enums.TripStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * BE-P03 (F-12, F-30, AC-06.1.2): 10 request đồng thời giữ đúng 1 ghế trên
 * PostgreSQL 16 thật - khóa bi quan + partial unique index chỉ cho 1 thành công,
 * 9 request còn lại nhận 409 (ApplicationException), không có 500.
 */
class PostgresConcurrencyIntegrationTest extends AbstractPostgresIntegrationTest {

    @Autowired private BookingService bookingService;
    @Autowired private JdbcTemplate jdbcTemplate;

    @Test
    void tenConcurrentBookingRequestsForOneSeat_exactlyOneSucceeds() throws Exception {
        BusCompany company = saveCompany("Concurrency Bus");
        UserAccount admin = addMember(company, CompanyMemberRoleType.COMPANY_ADMIN);
        UserAccount driverUser = addMember(company, CompanyMemberRoleType.DRIVER);
        DriverProfile driver = saveDriverProfile(driverUser, company);
        Area origin = saveArea("Hà Nội");
        Area destination = saveArea("Hải Phòng");
        Route route = saveRoute(company, origin, destination);
        Vehicle vehicle = saveVehicle(company, 4, "D1", "D2", "D3", "D4");
        Trip trip = saveTrip(route, "CC-" + uniqueSuffix(),
                OffsetDateTime.now(ZoneOffset.UTC).plusDays(1), TripStatus.SCHEDULED, TripSalesStatus.OPEN);
        assignVehicle(trip, vehicle, admin);
        assignDriver(trip, driver, admin);
        List<TripSeat> seats = snapshotSeats(trip, vehicle, "D1", "D2", "D3", "D4");
        TripSeat targetSeat = seats.get(0);

        int threads = 10;
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger success = new AtomicInteger();
        AtomicInteger conflict = new AtomicInteger();
        List<Throwable> unexpected = java.util.Collections.synchronizedList(new ArrayList<>());

        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                UserAccount customer = saveUser("Khách đồng thời " + i);
                futures.add(pool.submit(() -> {
                    try {
                        ready.countDown();
                        start.await(5, TimeUnit.SECONDS);
                        BookingResponse res = bookingService.createBooking(customer, request(trip, targetSeat));
                        if (res != null && res.getTickets() != null && !res.getTickets().isEmpty()) {
                            success.incrementAndGet();
                        }
                    } catch (ApplicationException ex) {
                        conflict.incrementAndGet();
                    } catch (Throwable ex) {
                        unexpected.add(ex);
                    }
                }));
            }
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            for (Future<?> f : futures) {
                f.get(10, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }

        unexpected.forEach(Throwable::printStackTrace);
        assertThat(unexpected).isEmpty();
        assertThat(success.get()).isEqualTo(1);
        assertThat(conflict.get()).isEqualTo(9);
        Integer active = jdbcTemplate.queryForObject(
                "select count(*) from tickets where trip_seat_id = ? and status in ('HOLDING','CONFIRMED')",
                Integer.class, targetSeat.getId());
        assertThat(active).isEqualTo(1);
        Integer totalBookings = jdbcTemplate.queryForObject(
                "select count(*) from bookings where trip_id = ?", Integer.class, trip.getId());
        assertThat(totalBookings).isEqualTo(1);
    }

    private CreateBookingRequest request(Trip trip, TripSeat seat) {
        CreateBookingRequest request = new CreateBookingRequest();
        request.setTripId(trip.getId());
        request.setContactName("Khách PG");
        request.setContactPhone("0912345678");
        CreateBookingRequest.PassengerItem item = new CreateBookingRequest.PassengerItem();
        item.setSeatId(seat.getId());
        item.setPassengerName("Hành khách PG");
        item.setPickupAddress("Bến xe Giáp Bát");
        item.setDropoffAddress("Bến xe Hải Phòng");
        request.setPassengers(List.of(item));
        return request;
    }
}
