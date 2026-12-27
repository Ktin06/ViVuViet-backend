package com.example.vivuviet.integration;

import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.booking.Booking;
import com.example.vivuviet.entity.booking.Ticket;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.entity.company.DriverProfile;
import com.example.vivuviet.entity.route.Route;
import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.entity.vehicle.Vehicle;
import com.example.vivuviet.util.Enums.BookingStatus;
import com.example.vivuviet.util.Enums.CompanyMemberRoleType;
import com.example.vivuviet.util.Enums.TicketStatus;
import com.example.vivuviet.util.Enums.TripSalesStatus;
import com.example.vivuviet.util.Enums.TripStatus;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * DR 12: Admin khóa tài xế thì tài xế không được dùng tiếp chức năng tài xế,
 * cả bằng phiên đang mở lẫn bằng lần đăng nhập mới.
 */
class PostgresSuspendedDriverAccessTests extends AbstractPostgresIntegrationTest {

    @Autowired private WebApplicationContext context;
    @Autowired private Filter springSecurityFilterChain;
    @Autowired private JdbcTemplate jdbcTemplate;

    private MockMvc mockMvc;
    private BusCompany company;
    private UserAccount admin;
    private UserAccount driverUser;
    private Trip trip;
    private Ticket ticket;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).addFilters(springSecurityFilterChain).build();
        company = saveCompany("Khóa tài xế");
        admin = addMember(company, CompanyMemberRoleType.COMPANY_ADMIN);
        driverUser = addMember(company, CompanyMemberRoleType.DRIVER);
        DriverProfile driver = saveDriverProfile(driverUser, company);
        Route route = saveRoute(company, saveArea("Hà Nội"), saveArea("Hải Phòng"));
        Vehicle vehicle = saveVehicle(company, 1, "A1");
        trip = saveTrip(route, "VC-" + uniqueSuffix().toUpperCase(),
                OffsetDateTime.now(ZoneOffset.UTC).plusMinutes(20), TripStatus.SCHEDULED, TripSalesStatus.OPEN);
        assignVehicle(trip, vehicle, admin);
        assignDriver(trip, driver, admin);
        Booking booking = saveBooking(trip, saveUser("Khách"), BookingStatus.CONFIRMED,
                OffsetDateTime.now(ZoneOffset.UTC).plusMinutes(5));
        ticket = saveTicket(booking, snapshotSeats(trip, vehicle, "A1").get(0), TicketStatus.CONFIRMED, trip.getFareAmount());
    }

    @Test
    void lockedDriver_existingAccessTokenCannotReadTrips() throws Exception {
        String token = JsonPath.read(login(), "$.wsResponse.accessToken");
        setDriverStatus("LOCKED");

        send(get("/me/driver-trips"), token, null).andExpect(status().isForbidden());
    }

    @Test
    void lockedDriver_cannotDepart() throws Exception {
        String token = JsonPath.read(login(), "$.wsResponse.accessToken");
        setDriverStatus("LOCKED");

        depart(token).andExpect(status().isForbidden());

        assertThat(tripRepository.findById(trip.getId()).orElseThrow().getStatus()).isEqualTo(TripStatus.SCHEDULED);
    }

    @Test
    void lockedDriver_cannotCollectPayment() throws Exception {
        String token = JsonPath.read(login(), "$.wsResponse.accessToken");
        setDriverStatus("LOCKED");

        collect(token).andExpect(status().isForbidden());

        assertThat(collections()).isZero();
    }

    /** Chỉ thu hồi phiên là chưa đủ: đăng nhập lại cũng không được dùng chức năng tài xế. */
    @Test
    void lockedDriver_loggingInAgainStillCannotUseDriverApi() throws Exception {
        setDriverStatus("LOCKED");
        String token = JsonPath.read(login(), "$.wsResponse.accessToken");

        send(get("/me/driver-trips"), token, null).andExpect(status().isForbidden());
        collect(token).andExpect(status().isForbidden());
    }

    @Test
    void lockingDriver_revokesRefreshSession() throws Exception {
        String refreshToken = JsonPath.read(login(), "$.wsResponse.refreshToken");
        setDriverStatus("LOCKED");

        refresh(refreshToken).andExpect(status().isUnauthorized());
    }

    /** Đối chứng: tài xế đang hoạt động làm việc bình thường. */
    @Test
    void activeDriver_canReadCollectAndDepart() throws Exception {
        String body = login();
        String token = JsonPath.read(body, "$.wsResponse.accessToken");

        send(get("/me/driver-trips"), token, null).andExpect(status().isOk());
        collect(token).andExpect(status().isOk());
        depart(token).andExpect(status().isOk());
        refresh(JsonPath.read(body, "$.wsResponse.refreshToken")).andExpect(status().isOk());

        assertThat(collections()).isEqualTo(1);
    }

    /** Đối chứng: mở khóa lại thì dùng được như trước. */
    @Test
    void unlockedDriver_canWorkAgain() throws Exception {
        setDriverStatus("LOCKED");
        setDriverStatus("ACTIVE");
        String token = JsonPath.read(login(), "$.wsResponse.accessToken");

        send(get("/me/driver-trips"), token, null).andExpect(status().isOk());
        depart(token).andExpect(status().isOk());
    }

    /** Đối chứng: khóa một tài xế không ảnh hưởng phiên của người khác trong nhà xe. */
    @Test
    void lockingDriver_doesNotTouchOtherSessions() throws Exception {
        String adminRefresh = JsonPath.read(login(admin), "$.wsResponse.refreshToken");
        setDriverStatus("LOCKED");

        refresh(adminRefresh).andExpect(status().isOk());
    }

    private String login() throws Exception {
        return login(driverUser);
    }

    private String login(UserAccount user) throws Exception {
        return send(post("/auth/login"), null,
                "{\"identifier\": \"%s\", \"password\": \"Password123!\"}".formatted(user.getEmail()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private ResultActions refresh(String refreshToken) throws Exception {
        return send(post("/auth/refresh"), null, "{\"refreshToken\": \"%s\"}".formatted(refreshToken));
    }

    private void setDriverStatus(String status) throws Exception {
        send(patch("/bus-companies/{c}/drivers/{d}/status", company.getId(), driverUser.getId()),
                tokenFor(admin), "{\"status\": \"%s\"}".formatted(status)).andExpect(status().isOk());
    }

    private ResultActions depart(String token) throws Exception {
        return send(patch("/me/driver-trips/{t}/status", trip.getId()), token, "{\"status\": \"IN_PROGRESS\"}");
    }

    private ResultActions collect(String token) throws Exception {
        return send(post("/me/driver-trips/{t}/passengers/{k}/collect-payment", trip.getId(), ticket.getId()),
                token, "{\"collectedAmount\": %d}".formatted(ticket.getFareAmount()));
    }

    private int collections() {
        return jdbcTemplate.queryForObject(
                "select count(*) from ticket_collections where ticket_id = ?", Integer.class, ticket.getId());
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String token, String body) throws Exception {
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content("{\"wsRequest\": " + body + "}");
        }
        return mockMvc.perform(request);
    }
}
