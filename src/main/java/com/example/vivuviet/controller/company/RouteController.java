package com.example.vivuviet.controller.company;

import com.example.vivuviet.dto.request.BaseRequest;
import com.example.vivuviet.dto.request.route.CreateRouteRequest;
import com.example.vivuviet.dto.request.route.UpdateRouteRequest;
import com.example.vivuviet.dto.response.BaseResponse;
import com.example.vivuviet.dto.response.route.RouteResponse;
import com.example.vivuviet.service.route.RouteService;
import com.example.vivuviet.util.Enums.RouteStatus;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/bus-companies/{companyId}/routes")
@RequiredArgsConstructor
public class RouteController {

    private final RouteService routeService;

    @GetMapping
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<List<RouteResponse>> listRoutes(
            @PathVariable UUID companyId,
            @RequestParam(required = false) RouteStatus status,
            @RequestParam(required = false) String q
    ) {
        return BaseResponse.ok(routeService.listRoutes(companyId, status, q));
    }

    @GetMapping("/{routeId}")
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<RouteResponse> getRoute(
            @PathVariable UUID companyId,
            @PathVariable UUID routeId
    ) {
        return BaseResponse.ok(routeService.getRoute(companyId, routeId));
    }

    @PostMapping
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<RouteResponse> createRoute(
            @PathVariable UUID companyId,
            @Valid @RequestBody BaseRequest<CreateRouteRequest> request
    ) {
        return BaseResponse.ok(routeService.createRoute(companyId, request.getWsRequest()));
    }

    @PatchMapping("/{routeId}")
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<RouteResponse> updateRoute(
            @PathVariable UUID companyId,
            @PathVariable UUID routeId,
            @Valid @RequestBody BaseRequest<UpdateRouteRequest> request
    ) {
        return BaseResponse.ok(routeService.updateRoute(companyId, routeId, request.getWsRequest()));
    }
}
