package com.example.vivuviet.config;

import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.booking.Booking;
import com.example.vivuviet.entity.booking.Ticket;
import com.example.vivuviet.entity.booking.TicketCollection;
import com.example.vivuviet.entity.booking.TripSeat;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.entity.company.CompanyMember;
import com.example.vivuviet.entity.company.CompanyMemberRole;
import com.example.vivuviet.entity.company.DriverProfile;
import com.example.vivuviet.entity.route.Area;
import com.example.vivuviet.entity.route.Route;
import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.entity.trip.TripDriverAssignment;
import com.example.vivuviet.entity.trip.TripHistoryEvent;
import com.example.vivuviet.entity.trip.TripIncident;
import com.example.vivuviet.entity.trip.TripVehicleAssignment;
import com.example.vivuviet.entity.vehicle.SeatLayout;
import com.example.vivuviet.entity.vehicle.SeatLayoutSeat;
import com.example.vivuviet.entity.vehicle.Vehicle;
import com.example.vivuviet.entity.vehicle.VehicleDocument;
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
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Component
@Profile("!test")
@ConditionalOnProperty(name = "app.seed.demo-data", havingValue = "true", matchIfMissing = false)
@RequiredArgsConstructor
public class DemoDataSeeder implements ApplicationRunner {

    private static final ZoneOffset VN_OFFSET = ZoneOffset.ofHours(7);

    private final AreaRepository areaRepository;
    private final BusCompanyRepository busCompanyRepository;
    private final UserRepository userRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final CompanyMemberRoleRepository companyMemberRoleRepository;
    private final DriverProfileRepository driverProfileRepository;
    private final VehicleRepository vehicleRepository;
    private final SeatLayoutRepository seatLayoutRepository;
    private final SeatLayoutSeatRepository seatLayoutSeatRepository;
    private final VehicleDocumentRepository vehicleDocumentRepository;
    private final RouteRepository routeRepository;
    private final TripRepository tripRepository;
    private final TripVehicleAssignmentRepository tripVehicleAssignmentRepository;
    private final TripDriverAssignmentRepository tripDriverAssignmentRepository;
    private final TripSeatRepository tripSeatRepository;
    private final TripHistoryEventRepository tripHistoryEventRepository;
    private final TripIncidentRepository tripIncidentRepository;
    private final BookingRepository bookingRepository;
    private final TicketRepository ticketRepository;
    private final TicketCollectionRepository ticketCollectionRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (busCompanyRepository.findBySlug("vivuviet-express").isPresent()) {
            log.info("Demo data already seeded, skipping.");
            return;
        }
        log.info("Seeding ViVuViet demo data...");

        Area hn = upsertArea("HN", "Hà Nội", "CITY");
        Area hp = upsertArea("HP", "Hải Phòng", "CITY");
        upsertArea("QN", "Quảng Ninh", "PROVINCE");
        upsertArea("NB", "Ninh Bình", "PROVINCE");
        upsertArea("DN", "Đà Nẵng", "CITY");
        upsertArea("HUE", "Huế", "CITY");
        Area hcm = upsertArea("HCM", "TP. Hồ Chí Minh", "CITY");
        Area dl = upsertArea("DL", "Đà Lạt", "CITY");
        upsertArea("VT", "Vũng Tàu", "CITY");

        BusCompany company = new BusCompany();
        company.setName("ViVuViet Express");
        company.setSlug("vivuviet-express");
        company.setTimezone("Asia/Ho_Chi_Minh");
        company.setStatus(BusCompanyStatus.ACTIVE);
        company = busCompanyRepository.save(company);

        String defaultHash = passwordEncoder.encode("Password123!");
        UserAccount admin = createUser("admin@vivuviet.vn", "0901000001", "Nguyễn Quản Trị", defaultHash);
        UserAccount driver1User = createUser("driver1@vivuviet.vn", "0902000001", "Trần Văn Tài", defaultHash);
        UserAccount driver2User = createUser("driver2@vivuviet.vn", "0902000002", "Lê Minh Đức", defaultHash);
        UserAccount customer1 = createUser("customer1@vivuviet.vn", "0903000001", "Phạm Thu Hà", defaultHash);
        UserAccount customer2 = createUser("customer2@vivuviet.vn", "0903000002", "Hoàng Quốc Bảo", defaultHash);

        createMember(company, admin, CompanyMemberRoleType.COMPANY_ADMIN);
        CompanyMember driver1Member = createMember(company, driver1User, CompanyMemberRoleType.DRIVER);
        CompanyMember driver2Member = createMember(company, driver2User, CompanyMemberRoleType.DRIVER);

        DriverProfile driver1 = createDriverProfile(driver1Member, "TX-001", "790123456789", "D2", LocalDate.now().plusYears(3));
        DriverProfile driver2 = createDriverProfile(driver2Member, "TX-002", "790987654321", "E", LocalDate.now().plusYears(2));

        Vehicle v1 = createVehicleWithLayoutAndDocs(company, "29B-12345", "Ford Transit Limousine", 9, "Limousine", 2023, 3, 3);
        Vehicle v2 = createVehicleWithLayoutAndDocs(company, "29B-67890", "Hyundai Solati", 16, "Ghế ngồi 16 chỗ", 2022, 4, 4);
        Vehicle v3 = createVehicleWithLayoutAndDocs(company, "51B-88888", "Thaco Mobihome", 12, "Giường nằm", 2024, 4, 3);

        Route rHnHp = createRoute(company, hn, hp, "HN-HP", "Hà Nội - Hải Phòng", 120, 120, 220_000L);
        Route rHpHn = createRoute(company, hp, hn, "HP-HN", "Hải Phòng - Hà Nội", 120, 120, 220_000L);
        Route rHcmDl = createRoute(company, hcm, dl, "HCM-DL", "TP.HCM - Đà Lạt", 310, 390, 350_000L);
        Route rDlHcm = createRoute(company, dl, hcm, "DL-HCM", "Đà Lạt - TP.HCM", 310, 390, 350_000L);

        OffsetDateTime now = OffsetDateTime.now(VN_OFFSET);

        // Trip 1: SCHEDULED + OPEN tomorrow
        Trip t1 = createTrip(rHnHp, "HNHP-001", now.plusDays(1).withHour(8).withMinute(0).withSecond(0).withNano(0),
                120, 220_000L, 400_000L, TripStatus.SCHEDULED, TripSalesStatus.OPEN, admin);
        assignVehicleAndDriver(t1, v1, driver1, DriverAssignmentStatus.ACCEPTED, admin);
        snapshotSeats(t1, v1);
        recordHistory(t1, TripHistoryEventType.PUBLISHED, admin, now.minusHours(2), "Mở bán vé tự động (demo)");

        // Trip 2: SCHEDULED + OPEN tomorrow afternoon (driver ASSIGNED)
        Trip t2 = createTrip(rHpHn, "HPHN-001", now.plusDays(1).withHour(14).withMinute(0).withSecond(0).withNano(0),
                120, 220_000L, 400_000L, TripStatus.SCHEDULED, TripSalesStatus.OPEN, admin);
        assignVehicleAndDriver(t2, v2, driver2, DriverAssignmentStatus.ASSIGNED, admin);
        snapshotSeats(t2, v2);
        recordHistory(t2, TripHistoryEventType.PUBLISHED, admin, now.minusHours(1), "Đã lên lịch mở bán");

        // Trip 3: IN_PROGRESS today with booking + incident
        Trip t3 = createTrip(rHcmDl, "HCMDL-001", now.minusHours(1), 390, 350_000L, 700_000L,
                TripStatus.IN_PROGRESS, TripSalesStatus.CLOSED, admin);
        t3.setActualDepartureAt(now.minusHours(1));
        t3 = tripRepository.save(t3);
        assignVehicleAndDriver(t3, v3, driver1, DriverAssignmentStatus.ACCEPTED, admin);
        List<TripSeat> t3Seats = snapshotSeats(t3, v3);
        recordHistory(t3, TripHistoryEventType.STARTED, driver1User, now.minusHours(1), "Xe đã xuất bến");

        Booking b3 = createBooking(t3, customer1, "BK-DEMO0001", BookingStatus.CONFIRMED, now.minusHours(3));
        Ticket tk3 = createTicket(b3, t3Seats.get(0), "TK-DEMO0001", customer1.getFullName(), customer1.getPhone(),
                "Bến xe Miền Đông mới", "Bến xe liên tỉnh Đà Lạt", 350_000L,
                TicketStatus.CONFIRMED, PassengerTripStatus.PICKED_UP, now.minusMinutes(50), null);
        createCollection(tk3, 350_000L, driver1User, now.minusMinutes(45));

        TripIncident incident = new TripIncident();
        incident.setTrip(t3);
        incident.setReportedBy(driver1User);
        incident.setIncidentType(IncidentType.TRAFFIC);
        incident.setDescription("Ùn tắc nhẹ tại trạm thu phí Long Thành, dự kiến trễ 15 phút.");
        incident.setStatus(IncidentStatus.OPEN);
        incident.setOpenedAt(now.minusMinutes(20));
        tripIncidentRepository.save(incident);

        // Trip 4: COMPLETED yesterday with 2 collected tickets
        OffsetDateTime t4Dep = now.minusDays(1).withHour(9).withMinute(0).withSecond(0).withNano(0);
        Trip t4 = createTrip(rHnHp, "HNHP-000", t4Dep, 120, 220_000L, 400_000L,
                TripStatus.COMPLETED, TripSalesStatus.CLOSED, admin);
        t4.setActualDepartureAt(t4Dep);
        t4.setActualArrivalAt(t4Dep.plusMinutes(120));
        t4 = tripRepository.save(t4);
        assignVehicleAndDriver(t4, v1, driver1, DriverAssignmentStatus.ACCEPTED, admin);
        List<TripSeat> t4Seats = snapshotSeats(t4, v1);
        recordHistory(t4, TripHistoryEventType.COMPLETED, driver1User, t4Dep.plusMinutes(120), "Chuyến xe hoàn thành an toàn");

        Booking b4 = createBooking(t4, customer2, "BK-DEMO0002", BookingStatus.CONFIRMED, now.minusDays(2));
        Ticket tk4a = createTicket(b4, t4Seats.get(0), "TK-DEMO0002", customer2.getFullName(), customer2.getPhone(),
                "Bến xe Gia Lâm", "Bến xe Thượng Lý", 220_000L,
                TicketStatus.CONFIRMED, PassengerTripStatus.DROPPED_OFF, t4Dep, t4Dep.plusMinutes(120));
        Ticket tk4b = createTicket(b4, t4Seats.get(1), "TK-DEMO0003", "Nguyễn Thị Mai", "0903000099",
                "Bến xe Gia Lâm", "Bến xe Thượng Lý", 220_000L,
                TicketStatus.CONFIRMED, PassengerTripStatus.DROPPED_OFF, t4Dep, t4Dep.plusMinutes(120));
        createCollection(tk4a, 220_000L, driver1User, t4Dep);
        createCollection(tk4b, 220_000L, driver1User, t4Dep);

        // Trip 5: DRAFT in 3 days
        Trip t5 = createTrip(rDlHcm, "DLHCM-001", now.plusDays(3).withHour(21).withMinute(0).withSecond(0).withNano(0),
                390, 350_000L, 700_000L, TripStatus.DRAFT, TripSalesStatus.CLOSED, admin);
        recordHistory(t5, TripHistoryEventType.CREATED, admin, now, "Tạo chuyến nháp");

        log.info("Seeded ViVuViet demo data successfully (company={}, routes=4, trips=5, vehicles=3).", company.getId());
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

        CompanyMemberRole memberRole = new CompanyMemberRole(member, role);
        companyMemberRoleRepository.save(memberRole);
        return member;
    }

    private DriverProfile createDriverProfile(CompanyMember member, String empCode, String licenseNo, String licenseClass, LocalDate expiresOn) {
        DriverProfile dp = new DriverProfile();
        dp.setMembership(member);
        dp.setEmployeeCode(empCode);
        dp.setLicenseNumber(licenseNo);
        dp.setLicenseClass(licenseClass);
        dp.setLicenseExpiresOn(expiresOn);
        dp.setStatus(DriverProfileStatus.ACTIVE);
        return driverProfileRepository.save(dp);
    }

    private Vehicle createVehicleWithLayoutAndDocs(BusCompany company, String plate, String model, int capacity, String type, int year, int rows, int cols) {
        Vehicle v = new Vehicle();
        v.setCompany(company);
        v.setPlateNormalized(plate);
        v.setVehicleModel(model);
        v.setPassengerCapacity(capacity);
        v.setVehicleType(type);
        v.setManufacturingYear(year);
        v.setFuelType("Dầu Diesel");
        v.setColor("Trắng");
        v.setStatus(VehicleStatus.ACTIVE);
        v = vehicleRepository.save(v);

        SeatLayout layout = new SeatLayout();
        layout.setVehicle(v);
        layout.setName("Sơ đồ mặc định " + capacity + " chỗ");
        layout = seatLayoutRepository.save(layout);

        List<SeatLayoutSeat> seats = new ArrayList<>();
        int count = 0;
        for (int r = 1; r <= rows && count < capacity; r++) {
            for (int c = 1; c <= cols && count < capacity; c++) {
                count++;
                SeatLayoutSeat s = new SeatLayoutSeat();
                s.setSeatLayout(layout);
                s.setSeatCode(String.format("%c%d", (char) ('A' + (r - 1)), c));
                s.setRowNo(r);
                s.setColumnNo(c);
                seats.add(s);
            }
        }
        seatLayoutSeatRepository.saveAll(seats);

        LocalDate today = LocalDate.now();
        saveDoc(v, VehicleDocumentType.REGISTRATION, "DK-" + plate, today.minusYears(1), today.plusYears(4), "Cục CSGT");
        saveDoc(v, VehicleDocumentType.INSPECTION, "KD-" + plate, today.minusMonths(3), today.plusMonths(9), "Trung tâm Đăng kiểm 29-01V");
        saveDoc(v, VehicleDocumentType.LIABILITY_INSURANCE, "BH-" + plate, today.minusMonths(2), today.plusMonths(10), "Bảo Việt");
        saveDoc(v, VehicleDocumentType.PHYSICAL_DAMAGE_INSURANCE, "VC-" + plate, today.minusMonths(4), today.plusMonths(8), "PVI");

        return v;
    }

    private void saveDoc(Vehicle v, VehicleDocumentType type, String number, LocalDate issued, LocalDate expires, String issuer) {
        VehicleDocument doc = new VehicleDocument();
        doc.setVehicle(v);
        doc.setDocumentType(type);
        doc.setDocumentNumber(number);
        doc.setIssuedOn(issued);
        doc.setExpiresOn(expires);
        doc.setIssuer(issuer);
        vehicleDocumentRepository.save(doc);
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

    private void assignVehicleAndDriver(Trip trip, Vehicle vehicle, DriverProfile driver, DriverAssignmentStatus status, UserAccount actor) {
        TripVehicleAssignment va = new TripVehicleAssignment();
        va.setTrip(trip);
        va.setVehicle(vehicle);
        va.setStatus(VehicleAssignmentStatus.ACTIVE);
        va.setAssignedBy(actor);
        va.setAssignedAt(OffsetDateTime.now(VN_OFFSET));
        tripVehicleAssignmentRepository.save(va);

        TripDriverAssignment da = new TripDriverAssignment();
        da.setTrip(trip);
        da.setDriverProfile(driver);
        da.setDutyRole(DriverDutyRole.PRIMARY);
        da.setAssignmentStatus(status);
        da.setAssignedBy(actor);
        da.setAssignedAt(OffsetDateTime.now(VN_OFFSET));
        if (status == DriverAssignmentStatus.ACCEPTED) {
            da.setAcceptedAt(OffsetDateTime.now(VN_OFFSET));
        }
        tripDriverAssignmentRepository.save(da);
    }

    private List<TripSeat> snapshotSeats(Trip trip, Vehicle vehicle) {
        SeatLayout layout = seatLayoutRepository.findByVehicleId(vehicle.getId()).orElseThrow();
        List<SeatLayoutSeat> layoutSeats = seatLayoutSeatRepository.findAllBySeatLayoutIdOrderByRowNoAscColumnNoAsc(layout.getId());
        List<TripSeat> tripSeats = new ArrayList<>();
        for (SeatLayoutSeat ls : layoutSeats) {
            TripSeat ts = new TripSeat();
            ts.setTrip(trip);
            ts.setSeatCode(ls.getSeatCode());
            ts.setRowNo(ls.getRowNo());
            ts.setColumnNo(ls.getColumnNo());
            tripSeats.add(ts);
        }
        return tripSeatRepository.saveAll(tripSeats);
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

    private Booking createBooking(Trip trip, UserAccount customer, String code, BookingStatus status, OffsetDateTime createdAt) {
        Booking b = new Booking();
        b.setTrip(trip);
        b.setCustomer(customer);
        b.setBookingCode(code);
        b.setContactName(customer.getFullName());
        b.setContactPhone(customer.getPhone());
        b.setContactEmail(customer.getEmail());
        b.setStatus(status);
        b.setHoldExpiresAt(createdAt.plusMinutes(5));
        if (status == BookingStatus.CONFIRMED) {
            b.setConfirmedAt(createdAt.plusMinutes(1));
        }
        return bookingRepository.save(b);
    }

    private Ticket createTicket(Booking booking, TripSeat seat, String code, String name, String phone,
                                String pickup, String dropoff, long fare, TicketStatus status,
                                PassengerTripStatus pts, OffsetDateTime boardedAt, OffsetDateTime completedAt) {
        Ticket t = new Ticket();
        t.setBooking(booking);
        t.setTripSeat(seat);
        t.setTicketCode(code);
        t.setPassengerName(name);
        t.setPassengerPhone(phone);
        t.setPickupAddress(pickup);
        t.setDropoffAddress(dropoff);
        t.setFareAmount(fare);
        t.setStatus(status);
        t.setPassengerTripStatus(pts);
        t.setBoardedAt(boardedAt);
        t.setCompletedAt(completedAt);
        return ticketRepository.save(t);
    }

    private void createCollection(Ticket ticket, long amount, UserAccount collector, OffsetDateTime at) {
        TicketCollection tc = new TicketCollection();
        tc.setTicket(ticket);
        tc.setCollectedAmount(amount);
        tc.setCollectedBy(collector);
        tc.setCollectedAt(at);
        ticketCollectionRepository.save(tc);
    }
}
