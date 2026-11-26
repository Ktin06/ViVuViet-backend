package com.example.vivuviet.service.trip;

import com.example.vivuviet.dto.request.trip.ResolveIncidentRequest;
import com.example.vivuviet.dto.request.trip.StartIncidentHandlingRequest;
import com.example.vivuviet.dto.response.trip.TripIncidentResponse;
import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.util.Enums.IncidentStatus;
import com.example.vivuviet.util.Enums.IncidentType;

import java.util.List;
import java.util.UUID;

public interface CompanyIncidentService {

    List<TripIncidentResponse> listIncidents(UUID companyId, IncidentStatus status, UUID tripId, IncidentType type);

    TripIncidentResponse startHandling(
            UUID companyId, UUID tripId, UUID incidentId, StartIncidentHandlingRequest request, UserAccount actor);

    TripIncidentResponse resolveIncident(
            UUID companyId, UUID tripId, UUID incidentId, ResolveIncidentRequest request, UserAccount actor);
}
