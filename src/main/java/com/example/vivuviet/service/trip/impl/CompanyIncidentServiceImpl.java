package com.example.vivuviet.service.trip.impl;

import com.example.vivuviet.dto.request.trip.ResolveIncidentRequest;
import com.example.vivuviet.dto.request.trip.StartIncidentHandlingRequest;
import com.example.vivuviet.dto.response.trip.TripIncidentResponse;
import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.company.CompanyMember;
import com.example.vivuviet.entity.trip.TripIncident;
import com.example.vivuviet.exception.ApplicationException;
import com.example.vivuviet.repository.company.CompanyMemberRepository;
import com.example.vivuviet.repository.trip.TripIncidentRepository;
import com.example.vivuviet.service.trip.CompanyIncidentService;
import com.example.vivuviet.util.Enums.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CompanyIncidentServiceImpl implements CompanyIncidentService {

    private final TripIncidentRepository tripIncidentRepository;
    private final CompanyMemberRepository companyMemberRepository;

    @Override
    @Transactional(readOnly = true)
    public List<TripIncidentResponse> listIncidents(
            UUID companyId, IncidentStatus status, UUID tripId, IncidentType type) {
        return tripIncidentRepository.searchByCompany(companyId, status, tripId, type).stream()
                .map(CompanyIncidentServiceImpl::toIncidentResponse)
                .toList();
    }

    @Override
    @Transactional
    public TripIncidentResponse startHandling(
            UUID companyId, UUID tripId, UUID incidentId, StartIncidentHandlingRequest request, UserAccount actor) {
        TripIncident incident = tripIncidentRepository.findByIdAndTripIdAndCompanyId(incidentId, tripId, companyId)
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy sự cố trên chuyến xe này"));

        if (incident.getStatus() == IncidentStatus.RESOLVED) {
            throw ApplicationException.conflict("Sự cố đã được đóng, không thể tiếp nhận lại");
        }
        if (incident.getStatus() != IncidentStatus.OPEN) {
            throw ApplicationException.conflict("Sự cố đã được tiếp nhận xử lý trước đó");
        }

        CompanyMember assignee = companyMemberRepository
                .findCompanyAdminByUserId(companyId, request.getAssignedToUserId())
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .orElseThrow(() -> ApplicationException.badRequest("Người phụ trách phải là quản trị viên đang hoạt động của nhà xe"));

        if (request.getPlannedAction() == null || request.getPlannedAction().isBlank()) {
            throw ApplicationException.badRequest("Phương án xử lý dự kiến không được để trống");
        }
        incident.setStatus(IncidentStatus.IN_PROGRESS);
        incident.setAssignedTo(assignee.getUser());
        incident.setPlannedAction(request.getPlannedAction().trim());
        incident.setHandlingNote(request.getHandlingNote() != null && !request.getHandlingNote().isBlank()
                ? request.getHandlingNote().trim()
                : null);
        incident.setStartedAt(OffsetDateTime.now(ZoneOffset.UTC));
        incident = tripIncidentRepository.saveAndFlush(incident);

        return toIncidentResponse(incident);
    }

    @Override
    @Transactional
    public TripIncidentResponse resolveIncident(
            UUID companyId, UUID tripId, UUID incidentId, ResolveIncidentRequest request, UserAccount actor) {
        TripIncident incident = tripIncidentRepository.findByIdAndTripIdAndCompanyId(incidentId, tripId, companyId)
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy sự cố trên chuyến xe này"));

        if (incident.getStatus() == IncidentStatus.RESOLVED) {
            throw ApplicationException.conflict("Sự cố đã được đóng trước đó");
        }

        if (request.getActualAction() == null || request.getActualAction().isBlank()) {
            throw ApplicationException.badRequest("Biện pháp xử lý thực tế không được để trống");
        }
        if (request.getResolutionNote() == null || request.getResolutionNote().isBlank()) {
            throw ApplicationException.badRequest("Ghi chú kết quả xử lý không được để trống");
        }
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        if (incident.getStartedAt() == null) {
            incident.setStartedAt(now);
        }
        if (incident.getAssignedTo() == null) {
            incident.setAssignedTo(actor);
        }
        incident.setStatus(IncidentStatus.RESOLVED);
        incident.setActualAction(request.getActualAction().trim());
        incident.setResolutionNote(request.getResolutionNote().trim());
        incident.setResolvedBy(actor);
        incident.setResolvedAt(now);
        incident = tripIncidentRepository.saveAndFlush(incident);

        return toIncidentResponse(incident);
    }

    public static TripIncidentResponse toIncidentResponse(TripIncident i) {
        return TripIncidentResponse.builder()
                .id(i.getId())
                .incidentCode("INC-" + i.getId().toString().substring(0, 8).toUpperCase())
                .tripId(i.getTrip().getId())
                .tripCode(i.getTrip().getTripCode())
                .type(i.getIncidentType())
                .typeLabel(typeLabel(i.getIncidentType()))
                .description(i.getDescription())
                .status(i.getStatus())
                .reportedById(i.getReportedBy().getId())
                .reportedByName(i.getReportedBy().getFullName())
                .openedAt(i.getOpenedAt())
                .assignedToId(i.getAssignedTo() != null ? i.getAssignedTo().getId() : null)
                .assignedToName(i.getAssignedTo() != null ? i.getAssignedTo().getFullName() : null)
                .plannedAction(i.getPlannedAction())
                .handlingNote(i.getHandlingNote())
                .startedAt(i.getStartedAt())
                .actualAction(i.getActualAction())
                .resolutionNote(i.getResolutionNote())
                .resolvedById(i.getResolvedBy() != null ? i.getResolvedBy().getId() : null)
                .resolvedByName(i.getResolvedBy() != null ? i.getResolvedBy().getFullName() : null)
                .resolvedAt(i.getResolvedAt())
                .build();
    }

    public static String typeLabel(IncidentType type) {
        return switch (type) {
            case VEHICLE_BREAKDOWN -> "Hỏng xe";
            case ACCIDENT -> "Tai nạn";
            case TRAFFIC -> "Kẹt xe / Giao thông";
            case PASSENGER -> "Sự cố hành khách";
            case PASSENGER_NO_SHOW -> "Khách không đến";
            case HEALTH -> "Sức khỏe";
            case OTHER -> "Khác";
        };
    }
}
