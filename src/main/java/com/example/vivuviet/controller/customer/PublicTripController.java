package com.example.vivuviet.controller.customer;

import com.example.vivuviet.dto.response.BaseResponse;
import com.example.vivuviet.dto.response.trip.TripResponse;
import com.example.vivuviet.dto.response.trip.TripSeatResponse;
import com.example.vivuviet.service.trip.TripService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/trips")
@RequiredArgsConstructor
public class PublicTripController {

    private final TripService tripService;

    @GetMapping
    public BaseResponse<List<TripResponse>> searchTrips(
            @RequestParam(required = false) UUID originAreaId,
            @RequestParam(required = false) UUID destinationAreaId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate departureDate
    ) {
        return BaseResponse.ok(tripService.searchPublicTrips(originAreaId, destinationAreaId, departureDate));
    }

    @GetMapping("/{tripId}")
    public BaseResponse<TripResponse> getTrip(
            @PathVariable UUID tripId,
            @RequestParam(defaultValue = "false") boolean includeSeats
    ) {
        return BaseResponse.ok(tripService.getPublicTrip(tripId, includeSeats));
    }

    @GetMapping("/{tripId}/seats")
    public BaseResponse<List<TripSeatResponse>> getTripSeats(@PathVariable UUID tripId) {
        return BaseResponse.ok(tripService.getPublicTripSeats(tripId));
    }
}
