package com.example.vivuviet.service.trip;

import com.example.vivuviet.dto.request.trip.AssignTripRequest;
import com.example.vivuviet.dto.request.trip.CancelTripRequest;
import com.example.vivuviet.dto.request.trip.CreateTripRequest;
import com.example.vivuviet.dto.request.trip.UpdateTripRequest;
import com.example.vivuviet.dto.response.trip.TripDetailResponse;
import com.example.vivuviet.dto.response.trip.TripFormOptionsResponse;
import com.example.vivuviet.dto.response.trip.TripResponse;
import com.example.vivuviet.dto.response.trip.TripSeatResponse;
import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.util.Enums.TripStatus;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface TripService {

    List<TripResponse> listCompanyTrips(UUID companyId, LocalDate date, TripStatus status, UUID routeId, String assignmentStatus);

    TripFormOptionsResponse getFormOptions(UUID companyId);

    TripDetailResponse getCompanyTripDetail(UUID companyId, UUID tripId);

    TripResponse createTrip(UUID companyId, CreateTripRequest request, UserAccount actor);

    TripResponse updateTrip(UUID companyId, UUID tripId, UpdateTripRequest request);

    TripResponse updateTrip(UUID companyId, UUID tripId, UpdateTripRequest request, UserAccount actor);

    TripResponse.AssignmentSummary assignTrip(UUID companyId, UUID tripId, AssignTripRequest request, UserAccount actor);

    TripResponse publishTrip(UUID companyId, UUID tripId, UserAccount actor);

    TripResponse cancelTrip(UUID companyId, UUID tripId, CancelTripRequest request, UserAccount actor);

    void deleteTrip(UUID companyId, UUID tripId);

    List<TripResponse> searchPublicTrips(UUID originAreaId, UUID destinationAreaId, LocalDate departureDate);

    TripResponse getPublicTrip(UUID tripId, boolean includeSeats);

    List<TripSeatResponse> getPublicTripSeats(UUID tripId);
}
