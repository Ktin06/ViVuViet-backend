package com.example.vivuviet.integration;

import com.example.vivuviet.dto.request.booking.CancelBookingRequest;
import com.example.vivuviet.dto.request.driver.CollectPaymentRequest;
import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.booking.Booking;
import com.example.vivuviet.entity.booking.Ticket;
import com.example.vivuviet.entity.booking.TripSeat;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.entity.company.DriverProfile;
import com.example.vivuviet.entity.route.Route;
import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.entity.vehicle.Vehicle;
import com.example.vivuviet.exception.ApplicationException;
import com.example.vivuviet.service.booking.BookingService;
import com.example.vivuviet.service.driver.DriverService;
import com.example.vivuviet.util.Enums.BookingStatus;
import com.example.vivuviet.util.Enums.CompanyMemberRoleType;
import com.example.vivuviet.util.Enums.TicketStatus;
import com.example.vivuviet.util.Enums.TripSalesStatus;
import com.example.vivuviet.util.Enums.TripStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * DR 07: khách hủy đơn đúng lúc tài xế thu tiền thì chỉ một bên được thành công.
 * Đơn đã thu tiền thì khách không tự hủy được; đơn đã hủy thì tài xế không thu tiền được.
 */
class PostgresCancelCollectRaceTests extends AbstractPostgresIntegrationTest {

    @Autowired private DriverService driverService;
    @Autowired private BookingService bookingService;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private PlatformTransactionManager transactionManager;

    private BusCompany company;
    private UserAccount admin;
    private UserAccount driverUser;
    private UserAccount customer;
    private Trip trip;
    private List<TripSeat> seats;
    private Booking booking;
    private List<Ticket> tickets;

    @BeforeEach
    void setUp() {
        company = saveCompany("Hủy và thu");
        admin = addMember(company, CompanyMemberRoleType.COMPANY_ADMIN);
        driverUser = addMember(company, CompanyMemberRoleType.DRIVER);
        DriverProfile driver = saveDriverProfile(driverUser, company);
        Route route = saveRoute(company, saveArea("Hà Nội"), saveArea("Hải Phòng"));
        Vehicle vehicle = saveVehicle(company, 3, "A1", "A2", "A3");
        trip = saveTrip(route, "VC-" + uniqueSuffix().toUpperCase(),
                OffsetDateTime.now(ZoneOffset.UTC).plusDays(1), TripStatus.SCHEDULED, TripSalesStatus.OPEN);
        assignVehicle(trip, vehicle, admin);
        assignDriver(trip, driver, admin);
        seats = snapshotSeats(trip, vehicle, "A1", "A2", "A3");
        customer = saveUser("Khách");
        newBooking();
    }

    @Test
    void customerCancelDuringCollect_isRejectedOnceMoneyIsCollected() throws Exception {
        ApplicationException error = raceAfter(() -> collect(tickets.get(0)), this::customerCancel);

        assertThat(collections()).isEqualTo(1);
        assertThat(error).as("khách hủy phải bị từ chối vì đã thu tiền").isNotNull();
        assertThat(error.getHttpStatus()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(error).hasMessageContaining("đã thu tiền");
        assertThat(bookingStatus()).isEqualTo("CONFIRMED");
    }

    /** Đối chứng: khách hủy trước thì tài xế không thu được. */
    @Test
    void collectDuringCustomerCancel_isRejected() throws Exception {
        ApplicationException error = raceAfter(this::customerCancel, () -> collect(tickets.get(0)));

        assertThat(error).isNotNull();
        assertThat(error.getHttpStatus()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(bookingStatus()).isEqualTo("CANCELLED");
        assertThat(collections()).isZero();
    }

    /** Đối chứng: nhà xe vẫn được hủy đơn đã thu tiền như trước. */
    @Test
    void companyCancelDuringCollect_stillAllowed() throws Exception {
        CancelBookingRequest request = new CancelBookingRequest();
        request.setReason("Nhà xe hủy");

        ApplicationException error = raceAfter(() -> collect(tickets.get(0)),
                () -> bookingService.cancelCompanyBooking(company.getId(), booking.getId(), request, admin));

        assertThat(error).isNull();
        assertThat(bookingStatus()).isEqualTo("CANCELLED");
        assertThat(collections()).isEqualTo(1);
    }

    /** Thả cả hai cùng lúc nhiều lần, đơn nhiều vé: không deadlock và không bao giờ vừa hủy vừa có tiền. */
    @Test
    void simultaneousCancelAndCollect_neverDeadlockNorBothSucceed() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            for (int round = 0; round < 20; round++) {
                if (round > 0) {
                    newBooking();
                }
                CyclicBarrier start = new CyclicBarrier(4);
                List<Future<Boolean>> results = new ArrayList<>();
                results.add(pool.submit(() -> attempt(start, this::customerCancel)));
                for (Ticket ticket : tickets) {
                    results.add(pool.submit(() -> attempt(start, () -> collect(ticket))));
                }
                boolean cancelled = results.get(0).get(15, TimeUnit.SECONDS);
                for (Future<Boolean> f : results) {
                    f.get(15, TimeUnit.SECONDS);
                }
                assertThat(bookingStatus()).isEqualTo(cancelled ? "CANCELLED" : "CONFIRMED");
                assertThat(cancelled && collections() > 0).as("lượt %d: đơn đã hủy mà vẫn có tiền thu", round).isFalse();
                jdbcTemplate.update("update tickets set status = 'CANCELLED' where booking_id = ?", booking.getId());
                jdbcTemplate.update("""
                        update bookings set status = 'CANCELLED', cancelled_at = coalesce(cancelled_at, now()) where id = ?
                        """, booking.getId());
            }
        } finally {
            pool.shutdownNow();
        }
    }

    /** Chỉ nuốt lỗi 409; lỗi khác (kể cả deadlock) làm test đỏ. */
    private boolean attempt(CyclicBarrier start, Runnable action) throws Exception {
        start.await(10, TimeUnit.SECONDS);
        try {
            action.run();
            return true;
        } catch (ApplicationException ex) {
            assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.CONFLICT);
            return false;
        }
    }

    private void newBooking() {
        booking = saveBooking(trip, customer, BookingStatus.CONFIRMED, OffsetDateTime.now(ZoneOffset.UTC).plusMinutes(5));
        tickets = seats.stream()
                .map(seat -> saveTicket(booking, seat, TicketStatus.CONFIRMED, trip.getFareAmount())).toList();
    }

    private void customerCancel() {
        bookingService.cancelCustomerBooking(customer, booking.getId(), null);
    }

    private void collect(Ticket ticket) {
        CollectPaymentRequest request = new CollectPaymentRequest();
        request.setCollectedAmount(ticket.getFareAmount());
        driverService.collectPayment(driverUser, trip.getId(), ticket.getId(), request);
    }

    private String bookingStatus() {
        return jdbcTemplate.queryForObject("select status from bookings where id = ?", String.class, booking.getId());
    }

    private int collections() {
        UUID id = booking.getId();
        return jdbcTemplate.queryForObject("""
                select count(*) from ticket_collections c join tickets t on t.id = c.ticket_id where t.booking_id = ?
                """, Integer.class, id);
    }

    /**
     * Chạy first trong transaction đang mở, cho second chạy song song đến khi PostgreSQL báo nó đang đợi khóa,
     * rồi mới commit first. Nhờ vậy thứ tự luôn cố định, không phụ thuộc may rủi.
     * Trả về lỗi nghiệp vụ của second, hoặc null nếu second thành công.
     */
    private ApplicationException raceAfter(Runnable first, Runnable second) throws Exception {
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            Future<ApplicationException> other = new TransactionTemplate(transactionManager).execute(tx -> {
                first.run();
                Future<ApplicationException> f = pool.submit(() -> {
                    try {
                        second.run();
                        return null;
                    } catch (ApplicationException ex) {
                        return ex;
                    }
                });
                awaitBlocked(f);
                return f;
            });
            return other.get(15, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }
    }

    private void awaitBlocked(Future<?> f) {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (System.nanoTime() < deadline) {
            Integer waiting = jdbcTemplate.queryForObject("""
                    select count(*) from pg_stat_activity
                    where datname = current_database() and wait_event_type = 'Lock'
                    """, Integer.class);
            if (waiting != null && waiting > 0) {
                return;
            }
            if (f.isDone()) {
                throw new AssertionError("Yêu cầu thứ hai chạy xong mà không đợi yêu cầu thứ nhất");
            }
            LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(20));
        }
        throw new AssertionError("Yêu cầu thứ hai không chạm khóa sau 10 giây");
    }
}
