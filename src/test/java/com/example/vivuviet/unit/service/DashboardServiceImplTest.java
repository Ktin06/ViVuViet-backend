package com.example.vivuviet.unit.service;

import com.example.vivuviet.dto.response.dashboard.DashboardOverviewResponse;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.exception.ApplicationException;
import com.example.vivuviet.repository.booking.BookingRepository;
import com.example.vivuviet.repository.booking.TicketCollectionRepository;
import com.example.vivuviet.repository.booking.TicketRepository;
import com.example.vivuviet.repository.booking.TripSeatRepository;
import com.example.vivuviet.repository.company.BusCompanyRepository;
import com.example.vivuviet.repository.company.CompanyMemberRepository;
import com.example.vivuviet.repository.company.DriverProfileRepository;
import com.example.vivuviet.repository.trip.TripDriverAssignmentRepository;
import com.example.vivuviet.repository.trip.TripIncidentRepository;
import com.example.vivuviet.repository.trip.TripRepository;
import com.example.vivuviet.repository.trip.TripVehicleAssignmentRepository;
import com.example.vivuviet.service.dashboard.DashboardServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardServiceImplTest {

    @Mock private BusCompanyRepository busCompanyRepository;
    @Mock private CompanyMemberRepository companyMemberRepository;
    @Mock private DriverProfileRepository driverProfileRepository;
    @Mock private BookingRepository bookingRepository;
    @Mock private TripRepository tripRepository;
    @Mock private TicketRepository ticketRepository;
    @Mock private TicketCollectionRepository ticketCollectionRepository;
    @Mock private TripSeatRepository tripSeatRepository;
    @Mock private TripVehicleAssignmentRepository vehicleAssignmentRepository;
    @Mock private TripDriverAssignmentRepository driverAssignmentRepository;
    @Mock private TripIncidentRepository tripIncidentRepository;

    @InjectMocks private DashboardServiceImpl dashboardService;

    private UUID companyId;
    private BusCompany company;

    @BeforeEach
    void setUp() {
        companyId = UUID.randomUUID();
        company = new BusCompany();
        company.setId(companyId);
        company.setTimezone("Asia/Ho_Chi_Minh");
    }

    @Test
    void getOverview_companyNotFound_throwsNotFound() {
        when(busCompanyRepository.findById(companyId)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> dashboardService.getOverview(companyId, null, null, 5))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("Không tìm thấy");
    }

    @Test
    void getOverview_fromAfterTo_throwsBadRequest() {
        when(busCompanyRepository.findById(companyId)).thenReturn(Optional.of(company));
        assertThatThrownBy(() -> dashboardService.getOverview(
                companyId, LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 5), 5))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("Ngày bắt đầu");
    }

    @Test
    @SuppressWarnings("unchecked")
    void getOverview_emptyDataset_returnsZeroedMetricsAndAccountStats() {
        when(busCompanyRepository.findById(companyId)).thenReturn(Optional.of(company));
        when(tripRepository.findCompanyTrips(any(), any(), any(), any(), any())).thenReturn(List.of());
        when(ticketRepository.findAllForCompanyTripsInRange(any(), any(), any(), any())).thenReturn(List.of());
        when(bookingRepository.findAll(any(Specification.class))).thenReturn(List.of());
        when(tripIncidentRepository.findOpenByCompanyId(any(), any())).thenReturn(List.of());
        when(companyMemberRepository.findCompanyAdmins(any(), any(), any())).thenReturn(List.of());
        when(driverProfileRepository.searchByCompany(any(), any(), any(), any(Pageable.class))).thenReturn(Page.empty());

        DashboardOverviewResponse res = dashboardService.getOverview(
                companyId, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 7), 5);

        assertThat(res.getSummary().getTotalTrips()).isZero();
        assertThat(res.getSummary().getConfirmedTickets()).isZero();
        assertThat(res.getTripPoints()).hasSize(7);
        assertThat(res.getAccountStats()).isNotNull();
    }
}
