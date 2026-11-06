package com.example.vivuviet.service.route.impl;

import com.example.vivuviet.dto.request.route.CreateRouteRequest;
import com.example.vivuviet.dto.request.route.UpdateRouteRequest;
import com.example.vivuviet.dto.response.route.RouteResponse;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.entity.route.Area;
import com.example.vivuviet.entity.route.Route;
import com.example.vivuviet.exception.ApplicationCode;
import com.example.vivuviet.exception.ApplicationException;
import com.example.vivuviet.repository.company.BusCompanyRepository;
import com.example.vivuviet.repository.route.AreaRepository;
import com.example.vivuviet.repository.route.RouteRepository;
import com.example.vivuviet.service.route.RouteService;
import com.example.vivuviet.util.Enums.AreaStatus;
import com.example.vivuviet.util.Enums.BusCompanyStatus;
import com.example.vivuviet.util.Enums.RouteStatus;
import com.example.vivuviet.util.NormalizationUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RouteServiceImpl implements RouteService {

    private final BusCompanyRepository busCompanyRepository;
    private final AreaRepository areaRepository;
    private final RouteRepository routeRepository;

    @Override
    @Transactional(readOnly = true)
    public List<RouteResponse> listRoutes(UUID companyId, RouteStatus status, String q) {
        requireActiveCompany(companyId);
        String pattern = StringUtils.hasText(q)
                ? "%" + q.trim().toLowerCase(Locale.ROOT)
                .replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%"
                : null;
        List<Route> routes = routeRepository.findAllByCompanyWithAreas(companyId, status, pattern);
        Map<UUID, Long> counts = routeRepository.countTripsByCompany(companyId).stream()
                .collect(Collectors.toMap(
                        RouteRepository.RouteTripCountProjection::getRouteId,
                        RouteRepository.RouteTripCountProjection::getTripCount));
        return routes.stream()
                .map(r -> toResponse(r, counts.getOrDefault(r.getId(), 0L)))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public RouteResponse getRoute(UUID companyId, UUID routeId) {
        requireActiveCompany(companyId);
        Route route = routeRepository.findByIdAndCompanyIdWithAreas(routeId, companyId)
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy tuyến đường"));
        long count = routeRepository.countTripsByCompany(companyId).stream()
                .filter(p -> p.getRouteId().equals(routeId))
                .mapToLong(RouteRepository.RouteTripCountProjection::getTripCount)
                .sum();
        return toResponse(route, count);
    }

    @Override
    @Transactional
    public RouteResponse createRoute(UUID companyId, CreateRouteRequest request) {
        BusCompany company = requireActiveCompany(companyId);
        if (request.getOriginAreaId().equals(request.getDestinationAreaId())) {
            throw ApplicationException.badRequest("Điểm đi và điểm đến không được trùng nhau");
        }
        String code = NormalizationUtils.normalizeCode(request.getCode());
        if (code == null) throw ApplicationException.badRequest("Mã tuyến không được để trống");
        String name = NormalizationUtils.trimToNull(request.getName());
        if (name == null) throw ApplicationException.badRequest("Tên tuyến không được để trống");
        if (request.getDistanceKm() != null && request.getDistanceKm().signum() <= 0) {
            throw ApplicationException.badRequest("Quãng đường phải lớn hơn 0");
        }
        if (request.getDurationMinutes() != null && request.getDurationMinutes() <= 0) {
            throw ApplicationException.badRequest("Thời gian di chuyển phải lớn hơn 0");
        }
        if (request.getBaseFareAmount() == null || request.getBaseFareAmount() <= 0) {
            throw ApplicationException.badRequest("Giá vé cơ bản phải lớn hơn 0");
        }
        if (routeRepository.existsByCompanyIdAndCodeIgnoreCase(companyId, code)) {
            throw ApplicationException.conflict(ApplicationCode.USER_EXITS, "Mã tuyến đã tồn tại trong nhà xe");
        }
        Area origin = areaRepository.findByIdAndStatus(request.getOriginAreaId(), AreaStatus.ACTIVE)
                .orElseThrow(() -> ApplicationException.badRequest("Điểm đi không tồn tại hoặc đang ngừng hoạt động"));
        Area destination = areaRepository.findByIdAndStatus(request.getDestinationAreaId(), AreaStatus.ACTIVE)
                .orElseThrow(() -> ApplicationException.badRequest("Điểm đến không tồn tại hoặc đang ngừng hoạt động"));

        Route route = new Route();
        route.setCompany(company);
        route.setCode(code);
        route.setName(name);
        route.setOriginArea(origin);
        route.setDestinationArea(destination);
        route.setDistanceKm(request.getDistanceKm());
        route.setDurationMinutes(request.getDurationMinutes());
        route.setBaseFareAmount(request.getBaseFareAmount());
        route.setStatus(RouteStatus.ACTIVE);
        return toResponse(routeRepository.saveAndFlush(route), 0L);
    }

    @Override
    @Transactional
    public RouteResponse updateRoute(UUID companyId, UUID routeId, UpdateRouteRequest request) {
        requireActiveCompany(companyId);
        Route route = routeRepository.findByIdAndCompanyIdWithAreas(routeId, companyId)
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy tuyến đường"));

        if (request.getCode() != null) {
            String code = NormalizationUtils.normalizeCode(request.getCode());
            if (code == null) throw ApplicationException.badRequest("Mã tuyến không được để trống");
            if (routeRepository.existsByCompanyIdAndCodeIgnoreCaseAndIdNot(companyId, code, routeId)) {
                throw ApplicationException.conflict(ApplicationCode.USER_EXITS, "Mã tuyến đã tồn tại trong nhà xe");
            }
            route.setCode(code);
        }
        if (request.getName() != null) {
            String name = NormalizationUtils.trimToNull(request.getName());
            if (name == null) throw ApplicationException.badRequest("Tên tuyến không được để trống");
            route.setName(name);
        }
        if (request.getOriginAreaId() != null) {
            route.setOriginArea(areaRepository.findByIdAndStatus(request.getOriginAreaId(), AreaStatus.ACTIVE)
                    .orElseThrow(() -> ApplicationException.badRequest("Điểm đi không hợp lệ")));
        }
        if (request.getDestinationAreaId() != null) {
            route.setDestinationArea(areaRepository.findByIdAndStatus(request.getDestinationAreaId(), AreaStatus.ACTIVE)
                    .orElseThrow(() -> ApplicationException.badRequest("Điểm đến không hợp lệ")));
        }
        if (route.getOriginArea().getId().equals(route.getDestinationArea().getId())) {
            throw ApplicationException.badRequest("Điểm đi và điểm đến không được trùng nhau");
        }
        if (request.getDistanceKm() != null) {
            if (request.getDistanceKm().signum() <= 0) throw ApplicationException.badRequest("Quãng đường phải lớn hơn 0");
            route.setDistanceKm(request.getDistanceKm());
        }
        if (request.getDurationMinutes() != null) {
            if (request.getDurationMinutes() <= 0) throw ApplicationException.badRequest("Thời gian di chuyển phải lớn hơn 0");
            route.setDurationMinutes(request.getDurationMinutes());
        }
        if (request.getBaseFareAmount() != null) {
            if (request.getBaseFareAmount() <= 0) throw ApplicationException.badRequest("Giá vé cơ bản phải lớn hơn 0");
            route.setBaseFareAmount(request.getBaseFareAmount());
        }
        if (request.getStatus() != null) route.setStatus(request.getStatus());

        Route saved = routeRepository.saveAndFlush(route);
        long count = routeRepository.countTripsByCompany(companyId).stream()
                .filter(p -> p.getRouteId().equals(routeId))
                .mapToLong(RouteRepository.RouteTripCountProjection::getTripCount)
                .sum();
        return toResponse(saved, count);
    }

    private BusCompany requireActiveCompany(UUID companyId) {
        return busCompanyRepository.findByIdAndStatus(companyId, BusCompanyStatus.ACTIVE)
                .orElseThrow(() -> ApplicationException.notFound("Nhà xe không tồn tại hoặc đã ngừng hoạt động"));
    }

    private RouteResponse toResponse(Route r, long tripCount) {
        return RouteResponse.builder()
                .id(r.getId())
                .companyId(r.getCompany().getId())
                .code(r.getCode())
                .name(r.getName())
                .originAreaId(r.getOriginArea().getId())
                .originAreaCode(r.getOriginArea().getCode())
                .originAreaName(r.getOriginArea().getName())
                .destinationAreaId(r.getDestinationArea().getId())
                .destinationAreaCode(r.getDestinationArea().getCode())
                .destinationAreaName(r.getDestinationArea().getName())
                .distanceKm(r.getDistanceKm())
                .durationMinutes(r.getDurationMinutes())
                .baseFareAmount(r.getBaseFareAmount())
                .tripCount(tripCount)
                .status(r.getStatus())
                .createdAt(r.getCreatedAt())
                .updatedAt(r.getUpdatedAt())
                .build();
    }
}
