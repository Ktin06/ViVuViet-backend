package com.example.vivuviet.integration;

import com.example.vivuviet.dto.request.driver.UpdateTripStatusRequest;
import com.example.vivuviet.dto.request.trip.CancelTripRequest;
import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.entity.company.DriverProfile;
import com.example.vivuviet.entity.route.Route;
import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.entity.vehicle.Vehicle;
import com.example.vivuviet.exception.ApplicationException;
import com.example.vivuviet.service.driver.DriverService;
import com.example.vivuviet.service.trip.TripService;
import com.example.vivuviet.util.Enums.CompanyMemberRoleType;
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
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * DR 06: nhà xe hủy chuyến đúng lúc tài xế bấm xuất bến thì chỉ một bên được thành công.
 * Trước khi sửa, tài xế ghi đè IN_PROGRESS lên chuyến vừa hủy và xóa mất thời điểm, lý do hủy.
 */
class PostgresCancelDepartRaceTests extends AbstractPostgresIntegrationTest {

    @Autowired private DriverService driverService;
    @Autowired private TripService tripService;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private PlatformTransactionManager transactionManager;

    private BusCompany company;
    private UserAccount admin;
    private UserAccount driverUser;
    private Trip trip;

    @BeforeEach
    void setUp() {
        company = saveCompany("Hủy và xuất bến");
        admin = addMember(company, CompanyMemberRoleType.COMPANY_ADMIN);
        driverUser = addMember(company, CompanyMemberRoleType.DRIVER);
        DriverProfile driver = saveDriverProfile(driverUser, company);
        Route route = saveRoute(company, saveArea("Hà Nội"), saveArea("Hải Phòng"));
        Vehicle vehicle = saveVehicle(company, 1, "A1");
        trip = saveTrip(route, "VC-" + uniqueSuffix().toUpperCase(),
                OffsetDateTime.now(ZoneOffset.UTC).plusMinutes(20), TripStatus.SCHEDULED, TripSalesStatus.OPEN);
        assignVehicle(trip, vehicle, admin);
        assignDriver(trip, driver, admin);
        snapshotSeats(trip, vehicle, "A1");
    }

    @Test
    void departDuringCancel_isRejectedAndCancellationIsKept() throws Exception {
        ApplicationException error = raceAfter(this::cancel, () -> depart(driverUser));

        Map<String, Object> saved = savedTrip();
        assertThat(saved.get("status")).as("chuyến đã hủy không được chạy lại").isEqualTo("CANCELLED");
        assertThat(saved.get("cancelled_at")).isNotNull();
        assertThat(saved.get("cancellation_reason")).isEqualTo("Xe hỏng");
        assertThat(saved.get("actual_departure_at")).isNull();
        assertThat(error).as("xuất bến phải bị từ chối").isNotNull();
        assertThat(error.getHttpStatus()).isEqualTo(HttpStatus.CONFLICT);
    }

    /** Đối chứng: xuất bến trước thì không hủy được nữa. */
    @Test
    void cancelDuringDepart_isRejected() throws Exception {
        ApplicationException error = raceAfter(() -> depart(driverUser), this::cancel);

        assertThat(error).isNotNull();
        assertThat(error.getHttpStatus()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(savedTrip().get("status")).isEqualTo("IN_PROGRESS");
        assertThat(savedTrip().get("cancelled_at")).isNull();
    }

    /** Đối chứng: không tranh chấp thì xuất bến rồi hoàn thành bình thường. */
    @Test
    void departThenComplete_worksWithoutContention() {
        depart(driverUser);
        updateStatus(driverUser, TripStatus.COMPLETED);

        assertThat(savedTrip().get("status")).isEqualTo("COMPLETED");
    }

    /** Đối chứng: tài xế không được phân công thì vẫn 404, và không phải đợi khóa của chuyến người khác. */
    @Test
    void unassignedDriver_gets404WithoutWaitingForTripLock() throws Exception {
        UserAccount stranger = addMember(company, CompanyMemberRoleType.DRIVER);
        saveDriverProfile(stranger, company);
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            HttpStatus status = new TransactionTemplate(transactionManager).execute(tx -> {
                cancel();
                try {
                    return pool.submit(() -> {
                        try {
                            depart(stranger);
                            return HttpStatus.OK;
                        } catch (ApplicationException ex) {
                            return ex.getHttpStatus();
                        }
                    }).get(5, TimeUnit.SECONDS);
                } catch (Exception ex) {
                    throw new AssertionError("Tài xế lạ phải nhận trả lời ngay", ex);
                }
            });
            assertThat(status).isEqualTo(HttpStatus.NOT_FOUND);
        } finally {
            pool.shutdownNow();
        }
    }

    private void cancel() {
        CancelTripRequest request = new CancelTripRequest();
        request.setReason("Xe hỏng");
        tripService.cancelTrip(company.getId(), trip.getId(), request, admin);
    }

    private void depart(UserAccount user) {
        updateStatus(user, TripStatus.IN_PROGRESS);
    }

    private void updateStatus(UserAccount user, TripStatus status) {
        UpdateTripStatusRequest request = new UpdateTripStatusRequest();
        request.setStatus(status);
        driverService.updateTripStatus(user, trip.getId(), request);
    }

    private Map<String, Object> savedTrip() {
        return jdbcTemplate.queryForMap("select * from trips where id = ?", trip.getId());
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
