package com.example.vivuviet.unit.service;

import com.example.vivuviet.dto.request.vehicle.ConfigureVehicleSeatsRequest;
import com.example.vivuviet.dto.request.vehicle.CreateVehicleRequest;
import com.example.vivuviet.dto.request.vehicle.UpdateVehicleRequest;
import com.example.vivuviet.dto.request.vehicle.VehicleDocumentRequest;
import com.example.vivuviet.dto.response.vehicle.VehicleDocumentResponse;
import com.example.vivuviet.dto.response.vehicle.VehicleResponse;
import com.example.vivuviet.dto.response.vehicle.VehicleSeatLayoutResponse;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.entity.vehicle.SeatLayout;
import com.example.vivuviet.entity.vehicle.Vehicle;
import com.example.vivuviet.entity.vehicle.VehicleDocument;
import com.example.vivuviet.exception.ApplicationException;
import com.example.vivuviet.repository.company.BusCompanyRepository;
import com.example.vivuviet.repository.trip.TripVehicleAssignmentRepository;
import com.example.vivuviet.repository.vehicle.SeatLayoutRepository;
import com.example.vivuviet.repository.vehicle.SeatLayoutSeatRepository;
import com.example.vivuviet.repository.vehicle.VehicleDocumentRepository;
import com.example.vivuviet.repository.vehicle.VehicleRepository;
import com.example.vivuviet.service.vehicle.VehicleServiceImpl;
import com.example.vivuviet.util.Enums.VehicleDocumentStatus;
import com.example.vivuviet.util.Enums.VehicleDocumentType;
import com.example.vivuviet.util.Enums.VehicleStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VehicleServiceImplTest {

    @Mock private VehicleRepository vehicleRepository;
    @Mock private VehicleDocumentRepository vehicleDocumentRepository;
    @Mock private SeatLayoutRepository seatLayoutRepository;
    @Mock private SeatLayoutSeatRepository seatLayoutSeatRepository;
    @Mock private TripVehicleAssignmentRepository vehicleAssignmentRepository;
    @Mock private BusCompanyRepository busCompanyRepository;

    @InjectMocks private VehicleServiceImpl vehicleService;

    private UUID companyId;
    private BusCompany company;
    private Vehicle vehicle;

    @BeforeEach
    void setUp() {
        companyId = UUID.randomUUID();
        company = new BusCompany();
        company.setId(companyId);

        vehicle = new Vehicle();
        vehicle.setId(UUID.randomUUID());
        vehicle.setCompany(company);
        vehicle.setPlateNormalized("29B12345");
        vehicle.setVehicleModel("Hyundai Universe");
        vehicle.setPassengerCapacity(40);
        vehicle.setStatus(VehicleStatus.ACTIVE);
    }

    @Test
    void createVehicle_normalizesPlateAndSaves() {
        CreateVehicleRequest req = new CreateVehicleRequest();
        req.setPlateNumber(" 29b-123.45 ");
        req.setVehicleModel(" Hyundai Universe ");
        req.setPassengerCapacity(40);

        when(busCompanyRepository.findById(companyId)).thenReturn(Optional.of(company));
        when(vehicleRepository.existsByCompanyIdAndPlateNormalized(companyId, "29B-123.45")).thenReturn(false);
        when(vehicleRepository.saveAndFlush(any(Vehicle.class))).thenAnswer(inv -> {
            Vehicle v = inv.getArgument(0);
            v.setId(UUID.randomUUID());
            return v;
        });

        VehicleResponse res = vehicleService.createVehicle(companyId, req);

        assertThat(res.getPlateNumber()).isEqualTo("29B-123.45");
        assertThat(res.getVehicleModel()).isEqualTo("Hyundai Universe");
        assertThat(res.getStatus()).isEqualTo(VehicleStatus.ACTIVE);
    }

    @Test
    void createVehicle_duplicatePlate_throwsConflict() {
        CreateVehicleRequest req = new CreateVehicleRequest();
        req.setPlateNumber("29B-12345");
        req.setVehicleModel("Thaco");
        req.setPassengerCapacity(29);

        when(busCompanyRepository.findById(companyId)).thenReturn(Optional.of(company));
        when(vehicleRepository.existsByCompanyIdAndPlateNormalized(companyId, "29B-12345")).thenReturn(true);

        assertThatThrownBy(() -> vehicleService.createVehicle(companyId, req))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("Biển số xe đã tồn tại");
    }

    @Test
    void createVehicle_BUG008_blankPlateOrNonPositiveCapacity_throwsBadRequest() {
        when(busCompanyRepository.findById(companyId)).thenReturn(Optional.of(company));

        CreateVehicleRequest req = new CreateVehicleRequest();
        req.setPlateNumber("   ");
        req.setVehicleModel("Thaco");
        req.setPassengerCapacity(20);
        assertThatThrownBy(() -> vehicleService.createVehicle(companyId, req))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("Biển số xe");

        req.setPlateNumber("29B11111");
        req.setPassengerCapacity(0);
        assertThatThrownBy(() -> vehicleService.createVehicle(companyId, req))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("Sức chứa");
    }

    @Test
    void updateVehicle_BUG008_blankModelOrCapacityZero_throwsBadRequest() {
        when(vehicleRepository.findByIdAndCompanyIdForUpdate(vehicle.getId(), companyId)).thenReturn(Optional.of(vehicle));
        UpdateVehicleRequest req = new UpdateVehicleRequest();
        req.setVehicleModel("   ");

        assertThatThrownBy(() -> vehicleService.updateVehicle(companyId, vehicle.getId(), req))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("Mẫu xe");
    }

    @Test
    void deleteVehicle_whenAssignedToActiveTrips_throwsConflict() {
        when(vehicleRepository.findByIdAndCompanyIdForUpdate(vehicle.getId(), companyId)).thenReturn(Optional.of(vehicle));
        when(vehicleAssignmentRepository.existsByVehicleId(vehicle.getId())).thenReturn(true);

        assertThatThrownBy(() -> vehicleService.deleteVehicle(companyId, vehicle.getId()))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("phân công chuyến");
    }

    @Test
    void configureSeats_duplicateSeatCode_throwsBadRequest() {
        ConfigureVehicleSeatsRequest.SeatItem s1 = new ConfigureVehicleSeatsRequest.SeatItem();
        s1.setSeatCode("a1");
        s1.setRowNo(1);
        s1.setColumnNo(1);
        ConfigureVehicleSeatsRequest.SeatItem s2 = new ConfigureVehicleSeatsRequest.SeatItem();
        s2.setSeatCode("A1");
        s2.setRowNo(1);
        s2.setColumnNo(2);

        ConfigureVehicleSeatsRequest req = new ConfigureVehicleSeatsRequest();
        req.setSeats(List.of(s1, s2));

        when(vehicleRepository.findByIdAndCompanyIdForUpdate(vehicle.getId(), companyId)).thenReturn(Optional.of(vehicle));

        assertThatThrownBy(() -> vehicleService.configureSeats(companyId, vehicle.getId(), req))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("Trùng mã ghế");
    }

    @Test
    void configureSeats_retiredVehicle_throwsConflict() {
        vehicle.setStatus(VehicleStatus.RETIRED);
        ConfigureVehicleSeatsRequest.SeatItem s1 = new ConfigureVehicleSeatsRequest.SeatItem();
        s1.setSeatCode("A1");
        s1.setRowNo(1);
        s1.setColumnNo(1);
        ConfigureVehicleSeatsRequest req = new ConfigureVehicleSeatsRequest();
        req.setSeats(List.of(s1));

        when(vehicleRepository.findByIdAndCompanyIdForUpdate(vehicle.getId(), companyId)).thenReturn(Optional.of(vehicle));

        assertThatThrownBy(() -> vehicleService.configureSeats(companyId, vehicle.getId(), req))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("ngừng hoạt động");
    }

    @Test
    void configureSeats_validLayout_replacesSeatsAndReturnsLayout() {
        ConfigureVehicleSeatsRequest.SeatItem s1 = new ConfigureVehicleSeatsRequest.SeatItem();
        s1.setSeatCode("a1");
        s1.setRowNo(1);
        s1.setColumnNo(1);
        ConfigureVehicleSeatsRequest req = new ConfigureVehicleSeatsRequest();
        req.setLayoutName("Standard");
        req.setSeats(List.of(s1));

        SeatLayout layout = new SeatLayout();
        layout.setId(UUID.randomUUID());
        layout.setVehicle(vehicle);
        layout.setName("Standard");

        when(vehicleRepository.findByIdAndCompanyIdForUpdate(vehicle.getId(), companyId)).thenReturn(Optional.of(vehicle));
        when(seatLayoutRepository.findByVehicleId(vehicle.getId())).thenReturn(Optional.of(layout));
        when(seatLayoutRepository.saveAndFlush(any(SeatLayout.class))).thenReturn(layout);
        when(seatLayoutSeatRepository.saveAllAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        VehicleSeatLayoutResponse res = vehicleService.configureSeats(companyId, vehicle.getId(), req);

        assertThat(res.getName()).isEqualTo("Standard");
        assertThat(res.getSeats()).hasSize(1);
        assertThat(res.getSeats().get(0).getSeatCode()).isEqualTo("A1");
        verify(seatLayoutSeatRepository).deleteAllBySeatLayoutId(layout.getId());
    }

    @Test
    void upsertDocument_expiryBeforeIssued_throwsBadRequest() {
        VehicleDocumentRequest req = new VehicleDocumentRequest();
        req.setDocumentNumber("DOC-1");
        req.setIssuedOn(LocalDate.now());
        req.setExpiresOn(LocalDate.now().minusDays(1));

        when(vehicleRepository.findByIdAndCompanyId(vehicle.getId(), companyId)).thenReturn(Optional.of(vehicle));

        assertThatThrownBy(() -> vehicleService.upsertDocument(companyId, vehicle.getId(), VehicleDocumentType.INSPECTION, req))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("hết hạn");
    }

    @Test
    void computeDocumentStatus_returnsExpiredNotYetValidOrValid() {
        VehicleDocument doc = new VehicleDocument();
        doc.setId(UUID.randomUUID());
        doc.setDocumentType(VehicleDocumentType.INSPECTION);
        doc.setExpiresOn(LocalDate.now().minusDays(2));
        VehicleDocumentResponse expired = vehicleService.toDocumentResponse(doc);
        assertThat(expired.getStatus()).isEqualTo(VehicleDocumentStatus.EXPIRED);

        doc.setIssuedOn(LocalDate.now().plusDays(1));
        doc.setExpiresOn(LocalDate.now().plusDays(10));
        assertThat(vehicleService.toDocumentResponse(doc).getStatus()).isEqualTo(VehicleDocumentStatus.NOT_YET_VALID);

        doc.setIssuedOn(LocalDate.now().minusDays(10));
        doc.setExpiresOn(LocalDate.now().plusDays(120));
        assertThat(vehicleService.toDocumentResponse(doc).getStatus()).isEqualTo(VehicleDocumentStatus.VALID);
    }
}
