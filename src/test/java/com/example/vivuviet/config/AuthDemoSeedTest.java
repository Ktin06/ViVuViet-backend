package com.example.vivuviet.config;

import com.example.vivuviet.repository.auth.UserRepository;
import com.example.vivuviet.repository.booking.BookingRepository;
import com.example.vivuviet.repository.booking.TicketCollectionRepository;
import com.example.vivuviet.repository.booking.TicketRepository;
import com.example.vivuviet.repository.booking.TripSeatRepository;
import com.example.vivuviet.repository.company.BusCompanyRepository;
import com.example.vivuviet.repository.company.CompanyMemberRepository;
import com.example.vivuviet.repository.company.CompanyMemberRoleRepository;
import com.example.vivuviet.repository.company.DriverProfileRepository;
import com.example.vivuviet.repository.route.AreaRepository;
import com.example.vivuviet.repository.route.RouteRepository;
import com.example.vivuviet.repository.trip.TripDriverAssignmentRepository;
import com.example.vivuviet.repository.trip.TripHistoryEventRepository;
import com.example.vivuviet.repository.trip.TripIncidentRepository;
import com.example.vivuviet.repository.trip.TripRepository;
import com.example.vivuviet.repository.trip.TripVehicleAssignmentRepository;
import com.example.vivuviet.repository.vehicle.SeatLayoutRepository;
import com.example.vivuviet.repository.vehicle.SeatLayoutSeatRepository;
import com.example.vivuviet.repository.vehicle.VehicleDocumentRepository;
import com.example.vivuviet.repository.vehicle.VehicleRepository;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * BE-P01 case 7/8: DemoDataSeeder chạy khi app.seed.demo-data=true (MẶC ĐỊNH bật ở mọi profile như origin/main)
 * và bị loại ở profile test. Seeding thật cần DB; ở đây kiểm chứng điều kiện bean
 * (seed khi mặc định/true, không seed khi đặt tường minh false).
 */
class AuthDemoSeedTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withBean(PasswordEncoder.class, () -> mock(PasswordEncoder.class))
            .withBean(AreaRepository.class, () -> mock(AreaRepository.class))
            .withBean(BusCompanyRepository.class, () -> mock(BusCompanyRepository.class))
            .withBean(UserRepository.class, () -> mock(UserRepository.class))
            .withBean(CompanyMemberRepository.class, () -> mock(CompanyMemberRepository.class))
            .withBean(CompanyMemberRoleRepository.class, () -> mock(CompanyMemberRoleRepository.class))
            .withBean(DriverProfileRepository.class, () -> mock(DriverProfileRepository.class))
            .withBean(VehicleRepository.class, () -> mock(VehicleRepository.class))
            .withBean(SeatLayoutRepository.class, () -> mock(SeatLayoutRepository.class))
            .withBean(SeatLayoutSeatRepository.class, () -> mock(SeatLayoutSeatRepository.class))
            .withBean(VehicleDocumentRepository.class, () -> mock(VehicleDocumentRepository.class))
            .withBean(RouteRepository.class, () -> mock(RouteRepository.class))
            .withBean(TripRepository.class, () -> mock(TripRepository.class))
            .withBean(TripVehicleAssignmentRepository.class, () -> mock(TripVehicleAssignmentRepository.class))
            .withBean(TripDriverAssignmentRepository.class, () -> mock(TripDriverAssignmentRepository.class))
            .withBean(TripSeatRepository.class, () -> mock(TripSeatRepository.class))
            .withBean(TripHistoryEventRepository.class, () -> mock(TripHistoryEventRepository.class))
            .withBean(TripIncidentRepository.class, () -> mock(TripIncidentRepository.class))
            .withBean(BookingRepository.class, () -> mock(BookingRepository.class))
            .withBean(TicketRepository.class, () -> mock(TicketRepository.class))
            .withBean(TicketCollectionRepository.class, () -> mock(TicketCollectionRepository.class))
            .withUserConfiguration(DemoDataSeeder.class);

    @Test
    void demoDataMissingByDefault_seederStillRegistered() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(DemoDataSeeder.class);
        });
    }

    @Test
    void demoDataFalse_seederNotRegistered_noDemoUserSeeded() {
        runner.withPropertyValues("app.seed.demo-data=false")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(DemoDataSeeder.class);
                });
    }

    @Test
    void demoDataTrue_seederRegistered_wouldSeedDemoUsers() {
        runner.withPropertyValues("app.seed.demo-data=true")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(DemoDataSeeder.class);
                });
    }

    @Test
    void demoDataTrueUnderTestProfile_seederStillExcluded() {
        runner.withPropertyValues("spring.profiles.active=test", "app.seed.demo-data=true")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(DemoDataSeeder.class);
                });
    }
}
