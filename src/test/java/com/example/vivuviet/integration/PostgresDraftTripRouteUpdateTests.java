package com.example.vivuviet.integration;

import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.entity.route.Route;
import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.service.trip.TripService;
import com.example.vivuviet.util.Enums.CompanyMemberRoleType;
import com.example.vivuviet.util.Enums.RouteStatus;
import com.example.vivuviet.util.Enums.TripSalesStatus;
import com.example.vivuviet.util.Enums.TripStatus;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * DR 09: đổi tuyến của chuyến nháp phải được lưu xuống database.
 * Gửi JSON qua HTTP để bản gốc (chưa có trường routeId) nhận yêu cầu và im lặng bỏ qua, đúng như lỗi đã báo.
 */
class PostgresDraftTripRouteUpdateTests extends AbstractPostgresIntegrationTest {

    @Autowired private WebApplicationContext context;
    @Autowired private Filter springSecurityFilterChain;
    @Autowired private TripService tripService;

    private MockMvc mockMvc;
    private BusCompany company;
    private UserAccount admin;
    private Route oldRoute;
    private Route newRoute;
    private Trip trip;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).addFilters(springSecurityFilterChain).build();
        company = saveCompany("Tuyến");
        admin = addMember(company, CompanyMemberRoleType.COMPANY_ADMIN);
        oldRoute = saveRoute(company, saveArea("Hà Nội"), saveArea("Vinh"));
        newRoute = saveRoute(company, saveArea("Hà Nội"), saveArea("Huế"));
        newRoute.setBaseFareAmount(350_000L);
        newRoute = routeRepository.saveAndFlush(newRoute);
        trip = saveDraft();
    }

    @Test
    void changeRoute_isPersistedWithFareOfNewRoute() throws Exception {
        update(trip, "{\"routeId\": \"%s\"}".formatted(newRoute.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.routeId").value(newRoute.getId().toString()));

        assertSaved(newRoute, 350_000L);
    }

    @Test
    void changeRoute_keepsFareSentByAdmin() throws Exception {
        update(trip, "{\"routeId\": \"%s\", \"fareAmount\": 300000}".formatted(newRoute.getId()))
                .andExpect(status().isOk());

        assertSaved(newRoute, 300_000L);
    }

    @Test
    void routeOfAnotherCompany_returns404() throws Exception {
        Route foreign = saveRoute(saveCompany("Khác"), saveArea("A"), saveArea("B"));

        update(trip, "{\"routeId\": \"%s\"}".formatted(foreign.getId())).andExpect(status().isNotFound());

        assertSaved(oldRoute, 120_000L);
    }

    @Test
    void inactiveRoute_returns400() throws Exception {
        newRoute.setStatus(RouteStatus.INACTIVE);
        newRoute = routeRepository.saveAndFlush(newRoute);

        update(trip, "{\"routeId\": \"%s\"}".formatted(newRoute.getId())).andExpect(status().isBadRequest());

        assertSaved(oldRoute, 120_000L);
    }

    /** Đối chứng: không gửi routeId thì tuyến và giá giữ nguyên. */
    @Test
    void withoutRouteId_keepsRouteAndFare() throws Exception {
        trip.setFareAmount(99_000L);
        trip = tripRepository.saveAndFlush(trip);

        update(trip, "{\"driverWage\": 50000}").andExpect(status().isOk());

        assertSaved(oldRoute, 99_000L);
    }

    /** Đối chứng: gửi lại đúng tuyến đang dùng thì không được ghi đè giá đã chỉnh, kể cả khi tuyến đã tạm ngừng. */
    @Test
    void sameRoute_keepsCustomFareEvenWhenRouteInactive() throws Exception {
        trip.setFareAmount(99_000L);
        trip = tripRepository.saveAndFlush(trip);
        oldRoute.setStatus(RouteStatus.INACTIVE);
        oldRoute = routeRepository.saveAndFlush(oldRoute);

        update(trip, "{\"routeId\": \"%s\"}".formatted(oldRoute.getId())).andExpect(status().isOk());

        assertSaved(oldRoute, 99_000L);
    }

    /** Đối chứng: chuyến đã mở bán vẫn không sửa được. */
    @Test
    void publishedTrip_returns409() throws Exception {
        trip.setStatus(TripStatus.SCHEDULED);
        trip.setSalesStatus(TripSalesStatus.OPEN);
        trip = tripRepository.saveAndFlush(trip);

        update(trip, "{\"routeId\": \"%s\"}".formatted(newRoute.getId())).andExpect(status().isConflict());

        assertSaved(oldRoute, 120_000L);
    }

    private Trip saveDraft() {
        return saveTrip(oldRoute, "VC-" + uniqueSuffix().toUpperCase(), OffsetDateTime.now(ZoneOffset.UTC).plusDays(3),
                TripStatus.DRAFT, TripSalesStatus.CLOSED);
    }

    private ResultActions update(Trip target, String body) throws Exception {
        return mockMvc.perform(patch("/bus-companies/{companyId}/trips/{tripId}", company.getId(), target.getId())
                .header("Authorization", "Bearer " + tokenFor(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"wsRequest\": " + body + "}"));
    }

    /** Đọc lại chuyến qua API chi tiết, giống lúc người dùng bấm F5. */
    private void assertSaved(Route route, long fare) {
        UUID tripId = trip.getId();
        var saved = tripService.getCompanyTripDetail(company.getId(), tripId).getTrip();
        assertThat(saved.getRouteId()).as("tuyến đọc lại từ database").isEqualTo(route.getId());
        assertThat(saved.getDestinationAreaId()).isEqualTo(route.getDestinationArea().getId());
        assertThat(saved.getBaseFareAmount()).as("giá vé").isEqualTo(fare);
    }
}
