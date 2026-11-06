package com.example.vivuviet.unit.service;

import com.example.vivuviet.dto.request.route.CreateRouteRequest;
import com.example.vivuviet.dto.request.route.UpdateRouteRequest;
import com.example.vivuviet.dto.response.route.RouteResponse;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.entity.route.Area;
import com.example.vivuviet.entity.route.Route;
import com.example.vivuviet.exception.ApplicationException;
import com.example.vivuviet.repository.company.BusCompanyRepository;
import com.example.vivuviet.repository.route.AreaRepository;
import com.example.vivuviet.repository.route.RouteRepository;
import com.example.vivuviet.service.route.impl.RouteServiceImpl;
import com.example.vivuviet.util.Enums.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RouteServiceImplTest {

    @Mock private BusCompanyRepository busCompanyRepository;
    @Mock private AreaRepository areaRepository;
    @Mock private RouteRepository routeRepository;

    @InjectMocks private RouteServiceImpl routeService;

    private UUID companyId;
    private BusCompany company;
    private Area hn;
    private Area hp;

    @BeforeEach
    void setUp() {
        companyId = UUID.randomUUID();
        company = new BusCompany();
        company.setId(companyId);
        company.setStatus(BusCompanyStatus.ACTIVE);

        hn = new Area();
        hn.setId(UUID.randomUUID());
        hn.setCode("HN");
        hn.setName("Hà Nội");

        hp = new Area();
        hp.setId(UUID.randomUUID());
        hp.setCode("HP");
        hp.setName("Hải Phòng");
    }

    @Test
    void createRoute_validRequest_savesNormalizedCodeAndReturnsResponse() {
        CreateRouteRequest req = new CreateRouteRequest();
        req.setCode("  hn-hp ");
        req.setName(" Hà Nội - Hải Phòng ");
        req.setOriginAreaId(hn.getId());
        req.setDestinationAreaId(hp.getId());
        req.setDistanceKm(BigDecimal.valueOf(120));
        req.setDurationMinutes(110);
        req.setBaseFareAmount(150_000L);

        when(busCompanyRepository.findByIdAndStatus(companyId, BusCompanyStatus.ACTIVE)).thenReturn(Optional.of(company));
        when(routeRepository.existsByCompanyIdAndCodeIgnoreCase(companyId, "HN-HP")).thenReturn(false);
        when(areaRepository.findByIdAndStatus(hn.getId(), AreaStatus.ACTIVE)).thenReturn(Optional.of(hn));
        when(areaRepository.findByIdAndStatus(hp.getId(), AreaStatus.ACTIVE)).thenReturn(Optional.of(hp));
        when(routeRepository.saveAndFlush(any(Route.class))).thenAnswer(inv -> {
            Route r = inv.getArgument(0);
            r.setId(UUID.randomUUID());
            return r;
        });

        RouteResponse res = routeService.createRoute(companyId, req);

        assertThat(res.getCode()).isEqualTo("HN-HP");
        assertThat(res.getName()).isEqualTo("Hà Nội - Hải Phòng");
        assertThat(res.getBaseFareAmount()).isEqualTo(150_000L);
        assertThat(res.getStatus()).isEqualTo(RouteStatus.ACTIVE);
    }

    @Test
    void createRoute_sameOriginAndDestination_throwsBadRequest() {
        CreateRouteRequest req = new CreateRouteRequest();
        req.setOriginAreaId(hn.getId());
        req.setDestinationAreaId(hn.getId());
        when(busCompanyRepository.findByIdAndStatus(companyId, BusCompanyStatus.ACTIVE)).thenReturn(Optional.of(company));

        assertThatThrownBy(() -> routeService.createRoute(companyId, req))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("không được trùng nhau");
    }

    @Test
    void createRoute_duplicateCode_throwsConflict() {
        CreateRouteRequest req = new CreateRouteRequest();
        req.setCode("HN-HP");
        req.setName("Route");
        req.setOriginAreaId(hn.getId());
        req.setDestinationAreaId(hp.getId());
        req.setBaseFareAmount(100_000L);

        when(busCompanyRepository.findByIdAndStatus(companyId, BusCompanyStatus.ACTIVE)).thenReturn(Optional.of(company));
        when(routeRepository.existsByCompanyIdAndCodeIgnoreCase(companyId, "HN-HP")).thenReturn(true);

        assertThatThrownBy(() -> routeService.createRoute(companyId, req))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("Mã tuyến đã tồn tại");
    }

    @Test
    void createRoute_BUG007_blankNameOrNonPositiveFare_throwsBadRequest() {
        CreateRouteRequest req = new CreateRouteRequest();
        req.setCode("HN-HP");
        req.setName("   ");
        req.setOriginAreaId(hn.getId());
        req.setDestinationAreaId(hp.getId());
        req.setBaseFareAmount(100_000L);

        when(busCompanyRepository.findByIdAndStatus(companyId, BusCompanyStatus.ACTIVE)).thenReturn(Optional.of(company));
        assertThatThrownBy(() -> routeService.createRoute(companyId, req))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("Tên tuyến");

        req.setName("Route A");
        req.setBaseFareAmount(0L);
        assertThatThrownBy(() -> routeService.createRoute(companyId, req))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("Giá vé cơ bản");
    }

    @Test
    void updateRoute_BUG007_nonPositiveDistanceOrDuration_throwsBadRequest() {
        Route existing = new Route();
        existing.setId(UUID.randomUUID());
        existing.setCompany(company);
        existing.setOriginArea(hn);
        existing.setDestinationArea(hp);

        when(busCompanyRepository.findByIdAndStatus(companyId, BusCompanyStatus.ACTIVE)).thenReturn(Optional.of(company));
        when(routeRepository.findByIdAndCompanyIdWithAreas(existing.getId(), companyId)).thenReturn(Optional.of(existing));

        UpdateRouteRequest req = new UpdateRouteRequest();
        req.setDistanceKm(BigDecimal.ZERO);

        assertThatThrownBy(() -> routeService.updateRoute(companyId, existing.getId(), req))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("Quãng đường");
    }

    @Test
    void listRoutes_mapsTripCountsFromProjection() {
        Route r = new Route();
        r.setId(UUID.randomUUID());
        r.setCompany(company);
        r.setCode("HN-HP");
        r.setName("HN - HP");
        r.setOriginArea(hn);
        r.setDestinationArea(hp);
        r.setBaseFareAmount(120_000L);
        r.setStatus(RouteStatus.ACTIVE);

        RouteRepository.RouteTripCountProjection proj = mock(RouteRepository.RouteTripCountProjection.class);
        when(proj.getRouteId()).thenReturn(r.getId());
        when(proj.getTripCount()).thenReturn(5L);

        when(busCompanyRepository.findByIdAndStatus(companyId, BusCompanyStatus.ACTIVE)).thenReturn(Optional.of(company));
        when(routeRepository.findAllByCompanyWithAreas(companyId, null, null)).thenReturn(List.of(r));
        when(routeRepository.countTripsByCompany(companyId)).thenReturn(List.of(proj));

        List<RouteResponse> result = routeService.listRoutes(companyId, null, null);
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getTripCount()).isEqualTo(5L);
    }

    @Test
    void getRoute_notFound_throwsNotFound() {
        UUID routeId = UUID.randomUUID();
        when(busCompanyRepository.findByIdAndStatus(companyId, BusCompanyStatus.ACTIVE)).thenReturn(Optional.of(company));
        when(routeRepository.findByIdAndCompanyIdWithAreas(routeId, companyId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> routeService.getRoute(companyId, routeId))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("Không tìm thấy tuyến đường");
    }
}
