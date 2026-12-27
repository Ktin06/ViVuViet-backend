package com.example.vivuviet.integration;

import com.example.vivuviet.dto.response.trip.TripDetailResponse;
import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.entity.company.DriverProfile;
import com.example.vivuviet.entity.route.Route;
import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.entity.vehicle.Vehicle;
import com.example.vivuviet.service.trip.TripService;
import com.example.vivuviet.util.Enums.CompanyMemberRoleType;
import com.example.vivuviet.util.Enums.TripSalesStatus;
import com.example.vivuviet.util.Enums.TripStatus;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * DR 11: đổi giờ cùng lúc với đổi xe hoặc tài xế của chuyến nháp phải được xét theo cặp mới (giờ mới, xe mới),
 * không được so giờ mới với xe cũ. Gửi JSON qua HTTP để bản chưa sửa nhận yêu cầu và bỏ qua trường lạ.
 */
class PostgresDraftTripScheduleAssignmentTests extends AbstractPostgresIntegrationTest {

    @Autowired private WebApplicationContext context;
    @Autowired private Filter springSecurityFilterChain;
    @Autowired private TripService tripService;
    @Autowired private JdbcTemplate jdbcTemplate;

    private MockMvc mockMvc;
    private BusCompany company;
    private UserAccount admin;
    private Route route;
    private Vehicle oldVehicle;
    private Vehicle newVehicle;
    private DriverProfile oldDriver;
    private DriverProfile newDriver;
    private Trip draft;
    private OffsetDateTime oldTime;
    private OffsetDateTime newTime;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).addFilters(springSecurityFilterChain).build();
        company = saveCompany("Giờ và xe");
        admin = addMember(company, CompanyMemberRoleType.COMPANY_ADMIN);
        route = saveRoute(company, saveArea("Hà Nội"), saveArea("Vinh"));
        oldVehicle = saveVehicle(company, 2, "A1", "A2");
        newVehicle = saveVehicle(company, 3, "B1", "B2", "B3");
        oldDriver = driver();
        newDriver = driver();
        oldTime = OffsetDateTime.now(ZoneOffset.UTC).plusDays(3).truncatedTo(ChronoUnit.HOURS);
        newTime = oldTime.plusHours(6);
        draft = saveTrip(route, code(), oldTime, TripStatus.DRAFT, TripSalesStatus.CLOSED);
        assignVehicle(draft, oldVehicle, admin);
        assignDriver(draft, oldDriver, admin);
        snapshotSeats(draft, oldVehicle, "A1", "A2");
    }

    @Test
    void newTimeWithNewVehicle_isAcceptedWhenOnlyOldVehicleIsBusy() throws Exception {
        publishedTrip(oldVehicle, driver());

        update(newTime, newVehicle, oldDriver).andExpect(status().isOk());

        assertSaved(newTime, newVehicle, oldDriver);
        assertThat(seatCodes()).containsExactly("B1", "B2", "B3");
    }

    @Test
    void newTimeWithNewDriver_isAcceptedWhenOnlyOldDriverIsBusy() throws Exception {
        publishedTrip(saveVehicle(company, 1, "C1"), oldDriver);

        update(newTime, oldVehicle, newDriver).andExpect(status().isOk());

        assertSaved(newTime, oldVehicle, newDriver);
        assertThat(driverStatus(newDriver)).isEqualTo("ASSIGNED");
        assertThat(driverStatus(oldDriver)).isEqualTo("REPLACED");
    }

    /** Xe mới cũng bận thì từ chối, và không được lưu dở dang phần nào. */
    @Test
    void busyNewVehicle_isRejectedAndNothingIsSaved() throws Exception {
        publishedTrip(newVehicle, driver());

        update(newTime, newVehicle, newDriver).andExpect(status().isConflict());

        assertSaved(oldTime, oldVehicle, oldDriver);
        assertThat(seatCodes()).containsExactly("A1", "A2");
    }

    @Test
    void vehicleOfAnotherCompany_isRejectedAndNothingIsSaved() throws Exception {
        Vehicle foreign = saveVehicle(saveCompany("Khác"), 1, "Z1");

        update(newTime, foreign, oldDriver).andExpect(status().isNotFound());

        assertSaved(oldTime, oldVehicle, oldDriver);
    }

    /** Đối chứng: chỉ đổi giờ mà xe đang gán bận vào giờ mới thì vẫn phải báo trùng. */
    @Test
    void newTimeOnly_stillConflictsWithCurrentVehicle() throws Exception {
        publishedTrip(oldVehicle, driver());

        update("{\"departureAt\": \"%s\"}".formatted(newTime)).andExpect(status().isConflict());

        assertSaved(oldTime, oldVehicle, oldDriver);
    }

    /** Đối chứng: chỉ đổi giờ thì xe, tài xế và việc tài xế đã nhận lệnh giữ nguyên. */
    @Test
    void newTimeOnly_keepsAssignment() throws Exception {
        update("{\"departureAt\": \"%s\"}".formatted(newTime)).andExpect(status().isOk());

        assertSaved(newTime, oldVehicle, oldDriver);
        assertThat(driverStatus(oldDriver)).isEqualTo("ACCEPTED");
    }

    /** Đối chứng: gửi lại đúng xe và tài xế đang gán thì không tạo phân công mới. */
    @Test
    void sameAssignment_isNotReplaced() throws Exception {
        update(newTime, oldVehicle, oldDriver).andExpect(status().isOk());

        assertSaved(newTime, oldVehicle, oldDriver);
        assertThat(driverStatus(oldDriver)).isEqualTo("ACCEPTED");
        assertThat(jdbcTemplate.queryForObject("select count(*) from trip_vehicle_assignments where trip_id = ?",
                Integer.class, draft.getId())).isEqualTo(1);
    }

    private DriverProfile driver() {
        return saveDriverProfile(addMember(company, CompanyMemberRoleType.DRIVER), company);
    }

    private String code() {
        return "VC-" + uniqueSuffix().toUpperCase();
    }

    /** Chuyến đã mở bán chạy đúng giờ mới, chiếm xe và tài xế truyền vào. */
    private void publishedTrip(Vehicle vehicle, DriverProfile driver) {
        Trip other = saveTrip(route, code(), newTime, TripStatus.SCHEDULED, TripSalesStatus.OPEN);
        assignVehicle(other, vehicle, admin);
        assignDriver(other, driver, admin);
    }

    private ResultActions update(OffsetDateTime departureAt, Vehicle vehicle, DriverProfile driver) throws Exception {
        return update("{\"departureAt\": \"%s\", \"vehicleId\": \"%s\", \"driverId\": \"%s\"}"
                .formatted(departureAt, vehicle.getId(), userId(driver)));
    }

    private ResultActions update(String body) throws Exception {
        return mockMvc.perform(patch("/bus-companies/{c}/trips/{t}", company.getId(), draft.getId())
                .header("Authorization", "Bearer " + tokenFor(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"wsRequest\": " + body + "}"));
    }

    private UUID userId(DriverProfile driver) {
        return jdbcTemplate.queryForObject("""
                select m.user_id from driver_profiles d join company_members m on m.id = d.membership_id where d.id = ?
                """, UUID.class, driver.getId());
    }

    private void assertSaved(OffsetDateTime departureAt, Vehicle vehicle, DriverProfile driver) {
        TripDetailResponse saved = tripService.getCompanyTripDetail(company.getId(), draft.getId());
        assertThat(saved.getTrip().getDepartureAt()).as("giờ đi").isAtSameInstantAs(departureAt);
        assertThat(saved.getAssignment().getVehicleId()).as("xe").isEqualTo(vehicle.getId());
        assertThat(saved.getAssignment().getDriverId()).as("tài xế").isEqualTo(userId(driver));
    }

    private String driverStatus(DriverProfile driver) {
        return jdbcTemplate.queryForObject("""
                select assignment_status from trip_driver_assignments where trip_id = ? and driver_profile_id = ?
                """, String.class, draft.getId(), driver.getId());
    }

    private List<String> seatCodes() {
        return jdbcTemplate.queryForList(
                "select seat_code from trip_seats where trip_id = ? order by seat_code", String.class, draft.getId());
    }
}
