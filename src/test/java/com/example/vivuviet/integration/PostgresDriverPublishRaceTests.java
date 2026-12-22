package com.example.vivuviet.integration;

import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.entity.company.DriverProfile;
import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.exception.ApplicationException;
import com.example.vivuviet.service.trip.TripService;
import com.example.vivuviet.util.Enums.CompanyMemberRoleType;
import com.example.vivuviet.util.Enums.TripSalesStatus;
import com.example.vivuviet.util.Enums.TripStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * BR-23 / AC-14.1.2: hai chuyến nháp chồng giờ, KHÁC xe nhưng CÙNG tài xế, được mở bán đồng thời.
 * Giao dịch A được giữ mở sau khi publish để thứ tự chạy luôn giống nhau ở mọi lần chạy.
 * Chạy trên PostgreSQL vì H2 khóa rộng hơn và che mất lỗi.
 */
class PostgresDriverPublishRaceTests extends AbstractPostgresIntegrationTest {

    @Autowired private TripService tripService;
    @Autowired private PlatformTransactionManager transactionManager;

    private BusCompany company;
    private UserAccount admin;
    private OffsetDateTime departure;

    @BeforeEach
    void setUp() {
        company = saveCompany("Race");
        admin = addMember(company, CompanyMemberRoleType.COMPANY_ADMIN);
        departure = OffsetDateTime.now(ZoneOffset.UTC).plusDays(3);
    }

    @Test
    void sameDriverOverlappingTrips_onlyOneIsPublished() throws Exception {
        DriverProfile driver = newDriver();
        Trip first = draft(driver, departure);
        Trip second = draft(driver, departure.plusMinutes(20));

        HttpStatus secondResult = publishConcurrently(first, second);

        assertThat(countScheduled(first, second)).isEqualTo(1);
        assertThat(secondResult).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void sameDriverNonOverlappingTrips_bothArePublished() throws Exception {
        DriverProfile driver = newDriver();
        Trip first = draft(driver, departure);
        Trip second = draft(driver, departure.plusHours(5));

        assertThat(publishConcurrently(first, second)).isEqualTo(HttpStatus.OK);
        assertThat(countScheduled(first, second)).isEqualTo(2);
    }

    @Test
    void differentDriversOverlappingTrips_bothArePublished() throws Exception {
        Trip first = draft(newDriver(), departure);
        Trip second = draft(newDriver(), departure.plusMinutes(20));

        assertThat(publishConcurrently(first, second)).isEqualTo(HttpStatus.OK);
        assertThat(countScheduled(first, second)).isEqualTo(2);
    }

    private HttpStatus publishConcurrently(Trip first, Trip second) throws Exception {
        CountDownLatch firstPublished = new CountDownLatch(1);
        CountDownLatch secondFinished = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<?> a = pool.submit(() -> new TransactionTemplate(transactionManager).execute(tx -> {
                tripService.publishTrip(company.getId(), first.getId(), admin);
                firstPublished.countDown();
                await(secondFinished, 2);
                return null;
            }));
            Future<HttpStatus> b = pool.submit(() -> {
                assertThat(await(firstPublished, 10)).isTrue();
                try {
                    tripService.publishTrip(company.getId(), second.getId(), admin);
                    return HttpStatus.OK;
                } catch (ApplicationException ex) {
                    return HttpStatus.valueOf(ex.getHttpStatus().value());
                } finally {
                    secondFinished.countDown();
                }
            });
            a.get(20, TimeUnit.SECONDS);
            return b.get(20, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }
    }

    private static boolean await(CountDownLatch latch, long seconds) {
        try {
            return latch.await(seconds, TimeUnit.SECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private DriverProfile newDriver() {
        return saveDriverProfile(saveUser("Tài xế"), company);
    }

    private Trip draft(DriverProfile driver, OffsetDateTime departureAt) {
        Trip trip = saveTrip(saveRoute(company, saveArea("Đi"), saveArea("Đến")),
                "RACE-" + uniqueSuffix(), departureAt, TripStatus.DRAFT, TripSalesStatus.CLOSED);
        assignVehicle(trip, saveVehicle(company, 1, "A1"), admin);
        assignDriver(trip, driver, admin);
        return trip;
    }

    private long countScheduled(Trip... trips) {
        return Stream.of(trips)
                .map(t -> tripRepository.findById(t.getId()).orElseThrow())
                .filter(t -> t.getStatus() == TripStatus.SCHEDULED)
                .count();
    }
}
