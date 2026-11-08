package com.example.vivuviet.config;

import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.entity.company.CompanyMember;
import com.example.vivuviet.entity.company.CompanyMemberRole;
import com.example.vivuviet.entity.route.Area;
import com.example.vivuviet.entity.route.Route;
import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.entity.trip.TripHistoryEvent;
import com.example.vivuviet.repository.auth.UserRepository;
import com.example.vivuviet.repository.company.BusCompanyRepository;
import com.example.vivuviet.repository.company.CompanyMemberRepository;
import com.example.vivuviet.repository.company.CompanyMemberRoleRepository;
import com.example.vivuviet.repository.route.AreaRepository;
import com.example.vivuviet.repository.route.RouteRepository;
import com.example.vivuviet.repository.trip.TripHistoryEventRepository;
import com.example.vivuviet.repository.trip.TripRepository;
import com.example.vivuviet.util.Enums.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

@Slf4j
@Component
@Profile("!test")
@ConditionalOnProperty(name = "app.seed.demo-data", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
public class DemoDataSeeder implements ApplicationRunner {

    private static final ZoneOffset VN_OFFSET = ZoneOffset.ofHours(7);

    private final AreaRepository areaRepository;
    private final BusCompanyRepository busCompanyRepository;
    private final UserRepository userRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final CompanyMemberRoleRepository companyMemberRoleRepository;
    private final RouteRepository routeRepository;
    private final TripRepository tripRepository;
    private final TripHistoryEventRepository tripHistoryEventRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (busCompanyRepository.findBySlug("vivuviet-express").isPresent()) {
            log.info("Demo data already seeded, skipping.");
            return;
        }
        log.info("Seeding ViVuViet Sprint 1 demo data...");

        Area hn = upsertArea("HN", "Hà Nội", "CITY");
        Area hp = upsertArea("HP", "Hải Phòng", "CITY");
        Area hcm = upsertArea("HCM", "TP. Hồ Chí Minh", "CITY");
        Area dl = upsertArea("DL", "Đà Lạt", "CITY");

        BusCompany company = new BusCompany();
        company.setName("ViVuViet Express");
        company.setSlug("vivuviet-express");
        company.setTimezone("Asia/Ho_Chi_Minh");
        company.setStatus(BusCompanyStatus.ACTIVE);
        company = busCompanyRepository.save(company);

        String defaultHash = passwordEncoder.encode("Password123!");
        UserAccount admin = createUser("admin@vivuviet.vn", "0901000001", "Nguyễn Quản Trị", defaultHash);
        createUser("customer1@vivuviet.vn", "0903000001", "Phạm Thu Hà", defaultHash);

        createMember(company, admin, CompanyMemberRoleType.COMPANY_ADMIN);

        Route rHnHp = createRoute(company, hn, hp, "HN-HP", "Hà Nội - Hải Phòng", 120, 120, 220_000L);
        Route rHcmDl = createRoute(company, hcm, dl, "HCM-DL", "TP.HCM - Đà Lạt", 310, 390, 350_000L);

        OffsetDateTime now = OffsetDateTime.now(VN_OFFSET);
        Trip t1 = createTrip(rHnHp, "HNHP-001", now.plusDays(1).withHour(8).withMinute(0).withSecond(0).withNano(0),
                120, 220_000L, 400_000L, TripStatus.DRAFT, TripSalesStatus.CLOSED, admin);
        recordHistory(t1, TripHistoryEventType.CREATED, admin, now, "Tạo chuyến mẫu Sprint 1");

        Trip t2 = createTrip(rHcmDl, "HCMDL-001", now.plusDays(2).withHour(22).withMinute(0).withSecond(0).withNano(0),
                390, 350_000L, 700_000L, TripStatus.DRAFT, TripSalesStatus.CLOSED, admin);
        recordHistory(t2, TripHistoryEventType.CREATED, admin, now, "Tạo chuyến mẫu Sprint 1");

        log.info("Seeded ViVuViet Sprint 1 demo data (company={}, routes=2, trips=2).", company.getId());
    }

    private Area upsertArea(String code, String name, String areaType) {
        return areaRepository.findByCode(code).orElseGet(() -> {
            Area a = new Area();
            a.setCode(code);
            a.setName(name);
            a.setAreaType(areaType);
            a.setStatus(AreaStatus.ACTIVE);
            return areaRepository.save(a);
        });
    }

    private UserAccount createUser(String email, String phone, String fullName, String passwordHash) {
        UserAccount user = new UserAccount();
        user.setEmail(email);
        user.setPhone(phone);
        user.setFullName(fullName);
        user.setPasswordHash(passwordHash);
        user.setAccountStatus(UserAccountStatus.ACTIVE);
        return userRepository.save(user);
    }

    private CompanyMember createMember(BusCompany company, UserAccount user, CompanyMemberRoleType role) {
        CompanyMember member = new CompanyMember();
        member.setCompany(company);
        member.setUser(user);
        member.setStatus(CompanyMemberStatus.ACTIVE);
        member = companyMemberRepository.save(member);

        companyMemberRoleRepository.save(new CompanyMemberRole(member, role));
        return member;
    }

    private Route createRoute(BusCompany company, Area origin, Area dest, String code, String name, int km, int mins, long fare) {
        Route r = new Route();
        r.setCompany(company);
        r.setOriginArea(origin);
        r.setDestinationArea(dest);
        r.setCode(code);
        r.setName(name);
        r.setDistanceKm(BigDecimal.valueOf(km));
        r.setDurationMinutes(mins);
        r.setBaseFareAmount(fare);
        r.setStatus(RouteStatus.ACTIVE);
        return routeRepository.save(r);
    }

    private Trip createTrip(Route route, String tripCode, OffsetDateTime dep, int durationMins, long fare,
                            long driverWage, TripStatus status, TripSalesStatus salesStatus, UserAccount creator) {
        Trip t = new Trip();
        t.setRoute(route);
        t.setTripCode(tripCode);
        t.setDepartureAt(dep);
        t.setExpectedArrivalAt(dep.plusMinutes(durationMins));
        t.setBookingCutoffAt(dep.minusMinutes(30));
        t.setFareAmount(fare);
        t.setDriverWage(driverWage);
        t.setStatus(status);
        t.setSalesStatus(salesStatus);
        t.setCreatedBy(creator);
        return tripRepository.save(t);
    }

    private void recordHistory(Trip trip, TripHistoryEventType eventType, UserAccount actor, OffsetDateTime occurredAt, String description) {
        TripHistoryEvent ev = new TripHistoryEvent();
        ev.setTrip(trip);
        ev.setEventType(eventType);
        ev.setActorUser(actor);
        ev.setOccurredAt(occurredAt);
        ev.setDescription(description);
        tripHistoryEventRepository.save(ev);
    }
}
