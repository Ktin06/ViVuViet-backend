package com.example.vivuviet.integration;

import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.booking.Booking;
import com.example.vivuviet.entity.booking.Ticket;
import com.example.vivuviet.entity.booking.TripSeat;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.util.Enums.CompanyMemberRoleType;
import com.example.vivuviet.entity.company.DriverProfile;
import com.example.vivuviet.entity.route.Area;
import com.example.vivuviet.entity.route.Route;
import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.entity.vehicle.Vehicle;
import com.example.vivuviet.util.Enums.BookingStatus;
import com.example.vivuviet.util.Enums.TicketStatus;
import com.example.vivuviet.util.Enums.TripSalesStatus;
import com.example.vivuviet.util.Enums.TripStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * BE-P03 (F-12, F-16, F-30): PostgreSQL 16 thật qua Testcontainers.
 * Flyway chạy V1..V8; kiểm chứng unique index chống double-booking, CHECK
 * ràng buộc dữ liệu liên hệ và giữ ghế đồng thời bằng index partial thật.
 */
class PostgresSchemaIntegrationTest extends AbstractPostgresIntegrationTest {

    @Autowired private JdbcTemplate jdbcTemplate;

    @Test
    void flywayV1ToV8_appliesAllMigrationsOnRealPostgres() {
        Integer applied = jdbcTemplate.queryForObject(
                "select count(*) from flyway_schema_history where success = true", Integer.class);
        Integer latest = jdbcTemplate.queryForObject(
                "select max(cast(version as integer)) from flyway_schema_history where success = true", Integer.class);
        assertThat(applied).isGreaterThanOrEqualTo(8);
        assertThat(latest).isGreaterThanOrEqualTo(8);

        Integer triggers = jdbcTemplate.queryForObject(
                "select count(*) from information_schema.triggers where trigger_schema = 'public'", Integer.class);
        assertThat(triggers).isGreaterThanOrEqualTo(5);

        String indexDef = jdbcTemplate.queryForObject(
                "select indexdef from pg_indexes where indexname = 'uk_tickets_active_seat'", String.class);
        assertThat(indexDef).containsIgnoringCase("UNIQUE").contains("HOLDING").contains("CONFIRMED");
    }

    @Test
    void ukTicketsActiveSeat_blocksSecondActiveTicketOnSameSeat() {
        Fixture fx = fixture();
        Booking first = saveBooking(fx.trip, fx.customer, BookingStatus.HOLDING, OffsetDateTime.now(ZoneOffset.UTC).plusMinutes(5));
        saveTicket(first, fx.seat, TicketStatus.HOLDING, 120_000L);

        Booking second = saveBooking(fx.trip, fx.customer, BookingStatus.HOLDING, OffsetDateTime.now(ZoneOffset.UTC).plusMinutes(5));
        assertThatThrownBy(() -> saveTicket(second, fx.seat, TicketStatus.HOLDING, 120_000L))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> saveTicket(second, fx.seat, TicketStatus.CONFIRMED, 120_000L))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Vé đã hủy không chiếm index partial -> đặt lại ghế được.
        Ticket cancelled = saveTicket(second, fx.seat, TicketStatus.CANCELLED, 120_000L);
        assertThat(cancelled.getId()).isNotNull();
    }

    @Test
    void twoThreadsHoldSameSeatOnPostgres_exactlyOneCommits() throws Exception {
        Fixture fx = fixture();
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger success = new AtomicInteger();
        AtomicInteger conflict = new AtomicInteger();
        AtomicInteger unexpected = new AtomicInteger();

        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<Future<?>> futures = List.of(pool.submit(() -> holdSeat(fx, ready, start, success, conflict, unexpected)),
                    pool.submit(() -> holdSeat(fx, ready, start, success, conflict, unexpected)));
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            for (Future<?> f : futures) {
                f.get(5, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }

        assertThat(success.get()).isEqualTo(1);
        assertThat(conflict.get()).isEqualTo(1);
        assertThat(unexpected.get()).isZero();
        Integer active = jdbcTemplate.queryForObject(
                "select count(*) from tickets where trip_seat_id = ? and status in ('HOLDING','CONFIRMED')",
                Integer.class, fx.seat.getId());
        assertThat(active).isEqualTo(1);
    }

    @Test
    void bookingContactPhoneColumn_rejectsNullAndOverflowValues() {
        Fixture fx = fixture();
        UserAccount customer = fx.customer;
        Booking booking = saveBooking(fx.trip, customer, BookingStatus.HOLDING, OffsetDateTime.now(ZoneOffset.UTC).plusMinutes(5));

        // Không có CHECK phone ở DB (validate ở service BE-P06); DB vẫn chặn NULL và vượt VARCHAR(30).
        assertThatThrownBy(() -> jdbcTemplate.update(
                "update bookings set contact_phone = null where id = ?", booking.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbcTemplate.update(
                "update bookings set contact_phone = ? where id = ?", "0".repeat(31), booking.getId()))
                .isInstanceOf(org.springframework.dao.DataAccessException.class);

        jdbcTemplate.update("update bookings set contact_phone = ? where id = ?", "0912345678", booking.getId());
        String stored = jdbcTemplate.queryForObject(
                "select contact_phone from bookings where id = ?", String.class, booking.getId());
        assertThat(stored).isEqualTo("0912345678");
    }

    private void holdSeat(Fixture fx, CountDownLatch ready, CountDownLatch start,
                          AtomicInteger success, AtomicInteger conflict, AtomicInteger unexpected) {
        try {
            Booking booking = saveBooking(fx.trip, fx.customer, BookingStatus.HOLDING,
                    OffsetDateTime.now(ZoneOffset.UTC).plusMinutes(5));
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            try {
                saveTicket(booking, fx.seat, TicketStatus.HOLDING, 120_000L);
                success.incrementAndGet();
            } catch (DataIntegrityViolationException ex) {
                conflict.incrementAndGet();
            }
        } catch (Exception ex) {
            unexpected.incrementAndGet();
        }
    }

    private Fixture fixture() {
        BusCompany company = saveCompany("Schema Bus");
        UserAccount admin = addMember(company, CompanyMemberRoleType.COMPANY_ADMIN);
        UserAccount driverUser = addMember(company, CompanyMemberRoleType.DRIVER);
        DriverProfile driver = saveDriverProfile(driverUser, company);
        Area origin = saveArea("Hà Nội");
        Area destination = saveArea("Thanh Hóa");
        Route route = saveRoute(company, origin, destination);
        Vehicle vehicle = saveVehicle(company, 2, "A1", "A2");
        UserAccount customer = saveUser("Khách Schema");
        Trip trip = saveTrip(route, "S-" + uniqueSuffix(), OffsetDateTime.now(ZoneOffset.UTC).plusDays(1),
                TripStatus.SCHEDULED, TripSalesStatus.OPEN);
        assignVehicle(trip, vehicle, admin);
        assignDriver(trip, driver, admin);
        List<TripSeat> seats = snapshotSeats(trip, vehicle, "A1", "A2");
        return new Fixture(trip, seats.get(0), customer);
    }

    private record Fixture(Trip trip, TripSeat seat, UserAccount customer) {
        UUID unused() {
            return trip.getId();
        }
    }
}
