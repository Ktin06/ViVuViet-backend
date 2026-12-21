package com.example.vivuviet.integration;

import com.example.vivuviet.dto.request.trip.AssignTripRequest;
import com.example.vivuviet.exception.ApplicationException;
import com.example.vivuviet.service.trip.TripService;
import com.example.vivuviet.util.Enums.CompanyMemberRoleType;
import com.example.vivuviet.util.Enums.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * BE-P05/BUG-02 (AC-14.1.2): 2 thread publish 2 chuyến DRAFT trùng giờ cùng
 * xe + tài xế - khóa bản ghi chuyến đảm bảo đúng 1 thành công, 1 nhận 409.
 */
class TripPublishConflictIntegrationTests extends AbstractTripIntegrationTest {

    @Autowired private TripService tripService;

    @Test
    void concurrentPublishOfTwoOverlappingDrafts_exactlyOneSucceeds() throws Exception {
        var company = saveCompany();
        var admin = saveUser("Admin P05C");
        addMember(company, admin, CompanyMemberRoleType.COMPANY_ADMIN);
        var route = saveRoute(company);
        var vehicle = saveVehicle(company, 2);
        var driverUser = saveDriver(company).getMembership().getUser();

        var base = OffsetDateTime.now(ZoneOffset.UTC).plusDays(3);
        var draft1 = saveTrip(route, "PC1-" + unique(), base, TripStatus.DRAFT, TripSalesStatus.CLOSED);
        var draft2 = saveTrip(route, "PC2-" + unique(), base.plusMinutes(20), TripStatus.DRAFT, TripSalesStatus.CLOSED);
        for (var draft : List.of(draft1, draft2)) {
            var req = new AssignTripRequest();
            req.setVehicleId(vehicle.getId());
            req.setDriverId(driverUser.getId());
            tripService.assignTrip(company.getId(), draft.getId(), req, admin);
        }

        CountDownLatch ready = new CountDownLatch(2), start = new CountDownLatch(1);
        AtomicInteger success = new AtomicInteger(), conflict = new AtomicInteger();
        List<Throwable> unexpected = Collections.synchronizedList(new ArrayList<>());
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (var draft : List.of(draft1, draft2)) {
                futures.add(pool.submit(() -> {
                    try {
                        ready.countDown();
                        start.await(5, TimeUnit.SECONDS);
                        if (tripService.publishTrip(company.getId(), draft.getId(), admin).getStatus() == TripStatus.SCHEDULED) success.incrementAndGet();
                    } catch (ApplicationException ex) {
                        if (ex.getHttpStatus() == HttpStatus.CONFLICT) conflict.incrementAndGet();
                        else unexpected.add(ex);
                    } catch (Throwable ex) {
                        unexpected.add(ex);
                    }
                }));
            }
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            for (Future<?> f : futures) f.get(10, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }

        unexpected.forEach(Throwable::printStackTrace);
        assertThat(unexpected).isEmpty();
        assertThat(success.get()).isEqualTo(1);
        assertThat(conflict.get()).isEqualTo(1);
        assertThat(List.of(draft1, draft2).stream()
                .map(t -> tripRepository.findById(t.getId()).orElseThrow())
                .filter(t -> t.getStatus() == TripStatus.SCHEDULED && t.getSalesStatus() == TripSalesStatus.OPEN)
                .count()).isEqualTo(1);
    }
}
