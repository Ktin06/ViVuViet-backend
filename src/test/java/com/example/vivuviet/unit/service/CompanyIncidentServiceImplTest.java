package com.example.vivuviet.unit.service;

import com.example.vivuviet.dto.request.trip.ResolveIncidentRequest;
import com.example.vivuviet.dto.request.trip.StartIncidentHandlingRequest;
import com.example.vivuviet.dto.response.trip.TripIncidentResponse;
import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.company.CompanyMember;
import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.entity.trip.TripIncident;
import com.example.vivuviet.exception.ApplicationException;
import com.example.vivuviet.repository.company.CompanyMemberRepository;
import com.example.vivuviet.repository.trip.TripIncidentRepository;
import com.example.vivuviet.service.trip.impl.CompanyIncidentServiceImpl;
import com.example.vivuviet.util.Enums.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CompanyIncidentServiceImplTest {

    @Mock private TripIncidentRepository tripIncidentRepository;
    @Mock private CompanyMemberRepository companyMemberRepository;

    @InjectMocks private CompanyIncidentServiceImpl incidentService;

    private UUID companyId;
    private UUID tripId;
    private UUID incidentId;
    private UserAccount actor;
    private TripIncident incident;

    @BeforeEach
    void setUp() {
        companyId = UUID.randomUUID();
        tripId = UUID.randomUUID();
        incidentId = UUID.randomUUID();

        actor = new UserAccount();
        actor.setId(UUID.randomUUID());
        actor.setFullName("Admin");

        UserAccount driver = new UserAccount();
        driver.setId(UUID.randomUUID());
        driver.setFullName("Tai Xe");

        Trip trip = new Trip();
        trip.setId(tripId);
        trip.setTripCode("TRIP-9");

        incident = new TripIncident();
        incident.setId(incidentId);
        incident.setTrip(trip);
        incident.setReportedBy(driver);
        incident.setIncidentType(IncidentType.VEHICLE_BREAKDOWN);
        incident.setDescription("Hong lop");
        incident.setStatus(IncidentStatus.OPEN);
        incident.setOpenedAt(OffsetDateTime.now(ZoneOffset.UTC));
    }

    @Test
    void startHandling_openIncident_transitionsToInProgress() {
        CompanyMember assignee = new CompanyMember();
        assignee.setUser(actor);
        assignee.setStatus(CompanyMemberStatus.ACTIVE);

        StartIncidentHandlingRequest req = new StartIncidentHandlingRequest();
        req.setAssignedToUserId(actor.getId());
        req.setPlannedAction("  Dieu xe du phong  ");

        when(tripIncidentRepository.findByIdAndTripIdAndCompanyId(incidentId, tripId, companyId))
                .thenReturn(Optional.of(incident));
        when(companyMemberRepository.findCompanyAdminByUserId(companyId, actor.getId()))
                .thenReturn(Optional.of(assignee));
        when(tripIncidentRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        TripIncidentResponse res = incidentService.startHandling(companyId, tripId, incidentId, req, actor);

        assertThat(res.getStatus()).isEqualTo(IncidentStatus.IN_PROGRESS);
        assertThat(res.getPlannedAction()).isEqualTo("Dieu xe du phong");
        assertThat(res.getStartedAt()).isNotNull();
    }

    @Test
    void startHandling_alreadyResolved_throwsConflict() {
        incident.setStatus(IncidentStatus.RESOLVED);
        when(tripIncidentRepository.findByIdAndTripIdAndCompanyId(incidentId, tripId, companyId))
                .thenReturn(Optional.of(incident));

        assertThatThrownBy(() -> incidentService.startHandling(companyId, tripId, incidentId, new StartIncidentHandlingRequest(), actor))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("đã được đóng");
    }

    @Test
    void startHandling_BUG010_blankPlannedAction_throwsBadRequestInsteadOfNpe() {
        CompanyMember assignee = new CompanyMember();
        assignee.setUser(actor);
        assignee.setStatus(CompanyMemberStatus.ACTIVE);
        StartIncidentHandlingRequest req = new StartIncidentHandlingRequest();
        req.setAssignedToUserId(actor.getId());
        req.setPlannedAction("   ");

        when(tripIncidentRepository.findByIdAndTripIdAndCompanyId(incidentId, tripId, companyId))
                .thenReturn(Optional.of(incident));
        when(companyMemberRepository.findCompanyAdminByUserId(companyId, actor.getId()))
                .thenReturn(Optional.of(assignee));

        assertThatThrownBy(() -> incidentService.startHandling(companyId, tripId, incidentId, req, actor))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("Phương án xử lý");
    }

    @Test
    void resolveIncident_inProgress_transitionsToResolved() {
        incident.setStatus(IncidentStatus.IN_PROGRESS);
        ResolveIncidentRequest req = new ResolveIncidentRequest();
        req.setActualAction("Da thay lop");
        req.setResolutionNote("Tiep tuc hanh trinh");

        when(tripIncidentRepository.findByIdAndTripIdAndCompanyId(incidentId, tripId, companyId))
                .thenReturn(Optional.of(incident));
        when(tripIncidentRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        TripIncidentResponse res = incidentService.resolveIncident(companyId, tripId, incidentId, req, actor);

        assertThat(res.getStatus()).isEqualTo(IncidentStatus.RESOLVED);
        assertThat(res.getResolvedById()).isEqualTo(actor.getId());
        assertThat(res.getResolvedAt()).isNotNull();
    }

    @Test
    void resolveIncident_BUG010_blankActualActionOrNote_throwsBadRequest() {
        ResolveIncidentRequest req = new ResolveIncidentRequest();
        req.setActualAction(null);
        req.setResolutionNote("note");
        when(tripIncidentRepository.findByIdAndTripIdAndCompanyId(incidentId, tripId, companyId))
                .thenReturn(Optional.of(incident));

        assertThatThrownBy(() -> incidentService.resolveIncident(companyId, tripId, incidentId, req, actor))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("Biện pháp xử lý");
    }

    @Test
    void listIncidents_mapsVietnameseTypeLabels() {
        when(tripIncidentRepository.searchByCompany(companyId, null, null, null)).thenReturn(List.of(incident));
        List<TripIncidentResponse> list = incidentService.listIncidents(companyId, null, null, null);
        assertThat(list).hasSize(1);
        assertThat(list.get(0).getTypeLabel()).isEqualTo("Hỏng xe");
    }
}
