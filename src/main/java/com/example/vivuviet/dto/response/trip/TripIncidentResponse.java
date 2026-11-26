package com.example.vivuviet.dto.response.trip;

import com.example.vivuviet.util.Enums.IncidentStatus;
import com.example.vivuviet.util.Enums.IncidentType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TripIncidentResponse {

    private UUID id;
    private String incidentCode;
    private UUID tripId;
    private String tripCode;
    private IncidentType type;
    private String typeLabel;
    private String description;
    private IncidentStatus status;
    private UUID reportedById;
    private String reportedByName;
    private OffsetDateTime openedAt;
    private UUID assignedToId;
    private String assignedToName;
    private String plannedAction;
    private String handlingNote;
    private OffsetDateTime startedAt;
    private String actualAction;
    private String resolutionNote;
    private UUID resolvedById;
    private String resolvedByName;
    private OffsetDateTime resolvedAt;
}
