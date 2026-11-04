package com.example.vivuviet.service.route;

import com.example.vivuviet.dto.request.route.CreateRouteRequest;
import com.example.vivuviet.dto.request.route.UpdateRouteRequest;
import com.example.vivuviet.dto.response.route.RouteResponse;
import com.example.vivuviet.util.Enums.RouteStatus;

import java.util.List;
import java.util.UUID;

public interface RouteService {

    List<RouteResponse> listRoutes(UUID companyId, RouteStatus status, String q);

    RouteResponse getRoute(UUID companyId, UUID routeId);

    RouteResponse createRoute(UUID companyId, CreateRouteRequest request);

    RouteResponse updateRoute(UUID companyId, UUID routeId, UpdateRouteRequest request);
}
