package com.example.vivuviet.service.vehicle;

import com.example.vivuviet.dto.request.vehicle.ConfigureVehicleSeatsRequest;
import com.example.vivuviet.dto.request.vehicle.CreateVehicleRequest;
import com.example.vivuviet.dto.request.vehicle.UpdateVehicleRequest;
import com.example.vivuviet.dto.request.vehicle.VehicleDocumentRequest;
import com.example.vivuviet.dto.response.vehicle.VehicleDetailResponse;
import com.example.vivuviet.dto.response.vehicle.VehicleDocumentResponse;
import com.example.vivuviet.dto.response.vehicle.VehicleListResponse;
import com.example.vivuviet.dto.response.vehicle.VehicleResponse;
import com.example.vivuviet.dto.response.vehicle.VehicleSeatLayoutResponse;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.entity.vehicle.SeatLayout;
import com.example.vivuviet.entity.vehicle.SeatLayoutSeat;
import com.example.vivuviet.entity.vehicle.Vehicle;
import com.example.vivuviet.entity.vehicle.VehicleDocument;
import com.example.vivuviet.exception.ApplicationException;
import com.example.vivuviet.repository.company.BusCompanyRepository;
import com.example.vivuviet.repository.trip.TripVehicleAssignmentRepository;
import com.example.vivuviet.repository.vehicle.SeatLayoutRepository;
import com.example.vivuviet.repository.vehicle.SeatLayoutSeatRepository;
import com.example.vivuviet.repository.vehicle.VehicleDocumentRepository;
import com.example.vivuviet.repository.vehicle.VehicleRepository;
import com.example.vivuviet.util.Enums.*;
import com.example.vivuviet.util.NormalizationUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class VehicleServiceImpl implements VehicleService {

    private final VehicleRepository vehicleRepository;
    private final VehicleDocumentRepository vehicleDocumentRepository;
    private final SeatLayoutRepository seatLayoutRepository;
    private final SeatLayoutSeatRepository seatLayoutSeatRepository;
    private final TripVehicleAssignmentRepository vehicleAssignmentRepository;
    private final BusCompanyRepository busCompanyRepository;

    @Override
    @Transactional(readOnly = true)
    public VehicleListResponse listVehicles(UUID companyId, String q, VehicleStatus status) {
        List<Vehicle> allVehicles = vehicleRepository.findAllByCompanyIdOrderByCreatedAtDesc(companyId);
        List<Vehicle> filtered = vehicleRepository.searchByCompany(companyId, status, NormalizationUtils.toLikePattern(q));

        List<UUID> filteredIds = filtered.stream().map(Vehicle::getId).toList();
        Map<UUID, LocalDate> inspectionByVehicle = new HashMap<>();
        Map<UUID, SeatLayout> layoutByVehicle = new HashMap<>();
        if (!filteredIds.isEmpty()) {
            for (VehicleDocument doc : vehicleDocumentRepository.findAllByVehicleIdInAndDocumentType(
                    filteredIds, VehicleDocumentType.INSPECTION)) {
                inspectionByVehicle.put(doc.getVehicle().getId(), doc.getExpiresOn());
            }
            for (SeatLayout layout : seatLayoutRepository.findAllByVehicleIdIn(filteredIds)) {
                layoutByVehicle.put(layout.getVehicle().getId(), layout);
            }
        }

        List<VehicleResponse> items = filtered.stream().map(v -> {
            SeatLayout layout = layoutByVehicle.get(v.getId());
            long configuredSeats = layout != null ? seatLayoutSeatRepository.countBySeatLayoutId(layout.getId()) : 0;
            return toVehicleResponse(v, inspectionByVehicle.get(v.getId()), layout != null, configuredSeats);
        }).toList();

        long active = allVehicles.stream().filter(v -> v.getStatus() == VehicleStatus.ACTIVE).count();
        long maintenance = allVehicles.stream().filter(v -> v.getStatus() == VehicleStatus.MAINTENANCE).count();
        long retired = allVehicles.stream().filter(v -> v.getStatus() == VehicleStatus.RETIRED).count();
        List<Integer> capacities = allVehicles.stream()
                .map(Vehicle::getPassengerCapacity)
                .distinct()
                .sorted()
                .toList();

        return VehicleListResponse.builder()
                .items(items)
                .summary(VehicleListResponse.Summary.builder()
                        .total(allVehicles.size())
                        .active(active)
                        .maintenance(maintenance)
                        .retired(retired)
                        .capacities(capacities)
                        .build())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public VehicleDetailResponse getVehicleDetail(UUID companyId, UUID vehicleId) {
        Vehicle vehicle = vehicleRepository.findByIdAndCompanyId(vehicleId, companyId)
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy xe"));

        List<VehicleDocument> docs = vehicleDocumentRepository.findAllByVehicleIdOrderByDocumentTypeAsc(vehicleId);
        LocalDate inspectionExpires = docs.stream()
                .filter(d -> d.getDocumentType() == VehicleDocumentType.INSPECTION)
                .map(VehicleDocument::getExpiresOn)
                .findFirst()
                .orElse(null);

        SeatLayout layout = seatLayoutRepository.findByVehicleId(vehicleId).orElse(null);
        VehicleSeatLayoutResponse layoutResponse = null;
        long configuredSeats = 0;
        if (layout != null) {
            List<SeatLayoutSeat> seats = seatLayoutSeatRepository.findAllBySeatLayoutIdOrderByRowNoAscColumnNoAsc(layout.getId());
            configuredSeats = seats.size();
            layoutResponse = toSeatLayoutResponse(layout, seats);
        }

        return VehicleDetailResponse.builder()
                .vehicle(toVehicleResponse(vehicle, inspectionExpires, layout != null, configuredSeats))
                .seatLayout(layoutResponse)
                .documents(docs.stream().map(this::toDocumentResponse).toList())
                .build();
    }

    @Override
    @Transactional
    public VehicleResponse createVehicle(UUID companyId, CreateVehicleRequest request) {
        BusCompany company = busCompanyRepository.findById(companyId)
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy nhà xe"));

        String plate = normalizePlate(request.getPlateNumber());
        if (plate.isEmpty()) {
            throw ApplicationException.badRequest("Biển số xe không được để trống");
        }
        if (request.getVehicleModel() == null || request.getVehicleModel().isBlank()) {
            throw ApplicationException.badRequest("Mẫu xe không được để trống");
        }
        if (request.getPassengerCapacity() == null || request.getPassengerCapacity() <= 0) {
            throw ApplicationException.badRequest("Sức chứa hành khách phải lớn hơn 0");
        }
        if (vehicleRepository.existsByCompanyIdAndPlateNormalized(companyId, plate)) {
            throw ApplicationException.conflict("Biển số xe đã tồn tại trong nhà xe");
        }

        Vehicle vehicle = new Vehicle();
        vehicle.setCompany(company);
        vehicle.setPlateNormalized(plate);
        vehicle.setVehicleModel(request.getVehicleModel().trim());
        vehicle.setPassengerCapacity(request.getPassengerCapacity());
        vehicle.setVehicleType(trimOrNull(request.getVehicleType()));
        vehicle.setManufacturingYear(request.getManufacturingYear());
        vehicle.setFuelType(trimOrNull(request.getFuelType()));
        vehicle.setColor(trimOrNull(request.getColor()));
        vehicle.setStatus(VehicleStatus.ACTIVE);
        vehicle = vehicleRepository.saveAndFlush(vehicle);

        if (request.getInspectionExpiresOn() != null) {
            upsertInspectionExpiry(vehicle, request.getInspectionExpiresOn());
        }

        return toVehicleResponse(vehicle, request.getInspectionExpiresOn(), false, 0);
    }

    @Override
    @Transactional
    public VehicleResponse updateVehicle(UUID companyId, UUID vehicleId, UpdateVehicleRequest request) {
        Vehicle vehicle = vehicleRepository.findByIdAndCompanyIdForUpdate(vehicleId, companyId)
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy xe"));

        if (request.getPlateNumber() != null) {
            String plate = normalizePlate(request.getPlateNumber());
            if (plate.isEmpty()) {
                throw ApplicationException.badRequest("Biển số xe không được để trống");
            }
            if (vehicleRepository.existsByCompanyIdAndPlateNormalizedAndIdNot(companyId, plate, vehicleId)) {
                throw ApplicationException.conflict("Biển số xe đã tồn tại trong nhà xe");
            }
            vehicle.setPlateNormalized(plate);
        }
        if (request.getVehicleModel() != null) {
            if (request.getVehicleModel().isBlank()) {
                throw ApplicationException.badRequest("Mẫu xe không được để trống");
            }
            vehicle.setVehicleModel(request.getVehicleModel().trim());
        }
        if (request.getPassengerCapacity() != null) {
            if (request.getPassengerCapacity() <= 0) {
                throw ApplicationException.badRequest("Sức chứa hành khách phải lớn hơn 0");
            }
            vehicle.setPassengerCapacity(request.getPassengerCapacity());
        }
        if (request.getVehicleType() != null) {
            vehicle.setVehicleType(trimOrNull(request.getVehicleType()));
        }
        if (request.getManufacturingYear() != null) {
            vehicle.setManufacturingYear(request.getManufacturingYear());
        }
        if (request.getFuelType() != null) {
            vehicle.setFuelType(trimOrNull(request.getFuelType()));
        }
        if (request.getColor() != null) {
            vehicle.setColor(trimOrNull(request.getColor()));
        }
        if (request.getStatus() != null) {
            vehicle.setStatus(request.getStatus());
        }
        vehicle = vehicleRepository.saveAndFlush(vehicle);

        LocalDate inspectionExpires;
        if (request.getInspectionExpiresOn() != null) {
            upsertInspectionExpiry(vehicle, request.getInspectionExpiresOn());
            inspectionExpires = request.getInspectionExpiresOn();
        } else {
            inspectionExpires = vehicleDocumentRepository
                    .findByVehicleIdAndDocumentType(vehicleId, VehicleDocumentType.INSPECTION)
                    .map(VehicleDocument::getExpiresOn)
                    .orElse(null);
        }

        SeatLayout layout = seatLayoutRepository.findByVehicleId(vehicleId).orElse(null);
        long configuredSeats = layout != null ? seatLayoutSeatRepository.countBySeatLayoutId(layout.getId()) : 0;
        return toVehicleResponse(vehicle, inspectionExpires, layout != null, configuredSeats);
    }

    @Override
    @Transactional
    public void deleteVehicle(UUID companyId, UUID vehicleId) {
        Vehicle vehicle = vehicleRepository.findByIdAndCompanyIdForUpdate(vehicleId, companyId)
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy xe"));
        if (vehicleAssignmentRepository.existsByVehicleId(vehicleId)) {
            throw ApplicationException.conflict("Xe đã được phân công chuyến, không thể xóa. Vui lòng chuyển sang trạng thái ngừng hoạt động (RETIRED)");
        }
        seatLayoutRepository.findByVehicleId(vehicleId).ifPresent(layout -> {
            seatLayoutSeatRepository.deleteAllBySeatLayoutId(layout.getId());
            seatLayoutRepository.delete(layout);
        });
        List<VehicleDocument> docs = vehicleDocumentRepository.findAllByVehicleIdOrderByDocumentTypeAsc(vehicleId);
        vehicleDocumentRepository.deleteAll(docs);
        vehicleRepository.delete(vehicle);
    }

    @Override
    @Transactional
    public VehicleSeatLayoutResponse configureSeats(UUID companyId, UUID vehicleId, ConfigureVehicleSeatsRequest request) {
        Vehicle vehicle = vehicleRepository.findByIdAndCompanyIdForUpdate(vehicleId, companyId)
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy xe"));
        if (vehicle.getStatus() == VehicleStatus.RETIRED) {
            throw ApplicationException.conflict("Không thể cấu hình sơ đồ ghế cho xe đã ngừng hoạt động");
        }

        Set<String> seenCodes = new HashSet<>();
        Set<String> seenPositions = new HashSet<>();
        for (ConfigureVehicleSeatsRequest.SeatItem item : request.getSeats()) {
            String code = item.getSeatCode().trim().toUpperCase();
            if (!seenCodes.add(code)) {
                throw ApplicationException.badRequest("Trùng mã ghế: " + code);
            }
            String pos = item.getRowNo() + ":" + item.getColumnNo();
            if (!seenPositions.add(pos)) {
                throw ApplicationException.badRequest("Trùng tọa độ ghế hàng " + item.getRowNo() + " cột " + item.getColumnNo());
            }
        }

        ensureLayoutNotUsedByPublishedTrip(vehicleId, request.getSeats());

        // Update in-place on the single SeatLayout (0 orphan records)
        SeatLayout layout = seatLayoutRepository.findByVehicleId(vehicleId).orElseGet(() -> {
            SeatLayout created = new SeatLayout();
            created.setVehicle(vehicle);
            created.setName("Sơ đồ ghế " + vehicle.getPlateNormalized());
            return created;
        });
        if (request.getLayoutName() != null && !request.getLayoutName().isBlank()) {
            layout.setName(request.getLayoutName().trim());
        }
        layout = seatLayoutRepository.saveAndFlush(layout);

        seatLayoutSeatRepository.deleteAllBySeatLayoutId(layout.getId());
        seatLayoutSeatRepository.flush();

        List<SeatLayoutSeat> newSeats = new ArrayList<>();
        for (ConfigureVehicleSeatsRequest.SeatItem item : request.getSeats()) {
            SeatLayoutSeat seat = new SeatLayoutSeat();
            seat.setSeatLayout(layout);
            seat.setSeatCode(item.getSeatCode().trim().toUpperCase());
            seat.setRowNo(item.getRowNo());
            seat.setColumnNo(item.getColumnNo());
            newSeats.add(seat);
        }
        newSeats = seatLayoutSeatRepository.saveAllAndFlush(newSeats);

        vehicle.setPassengerCapacity(newSeats.size());
        vehicleRepository.saveAndFlush(vehicle);

        return toSeatLayoutResponse(layout, newSeats);
    }

    /**
     * Chuyến đã mở bán bán vé theo bản chép sơ đồ ghế, nên đổi sơ đồ của xe lúc này sẽ bán quá số ghế thật.
     * Chặn cả khi chưa có vé: đặt vé khóa dòng chuyến, còn ở đây khóa dòng xe, hai bên không chờ nhau.
     * Mở bán (publishTrip) cũng khóa dòng xe nên không thể chen vào giữa lúc kiểm và lúc lưu.
     */
    private void ensureLayoutNotUsedByPublishedTrip(
            UUID vehicleId, List<ConfigureVehicleSeatsRequest.SeatItem> requestedSeats) {
        List<String> tripCodes = vehicleAssignmentRepository.findPublishedTripCodesByVehicleId(vehicleId);
        if (tripCodes.isEmpty()) {
            return;
        }
        Set<String> current = new HashSet<>();
        seatLayoutRepository.findByVehicleId(vehicleId).ifPresent(layout -> seatLayoutSeatRepository
                .findAllBySeatLayoutIdOrderByRowNoAscColumnNoAsc(layout.getId())
                .forEach(s -> current.add(seatKey(s.getSeatCode(), s.getRowNo(), s.getColumnNo()))));
        Set<String> requested = new HashSet<>();
        requestedSeats.forEach(s -> requested.add(
                seatKey(s.getSeatCode().trim().toUpperCase(), s.getRowNo(), s.getColumnNo())));
        if (!current.equals(requested)) {
            throw ApplicationException.conflict("Xe đang được dùng cho chuyến " + String.join(", ", tripCodes)
                    + " đã mở bán, không thể đổi sơ đồ ghế");
        }
    }

    private static String seatKey(String seatCode, Integer rowNo, Integer columnNo) {
        return seatCode + "@" + rowNo + ":" + columnNo;
    }

    @Override
    @Transactional
    public VehicleDocumentResponse upsertDocument(
            UUID companyId, UUID vehicleId, VehicleDocumentType type, VehicleDocumentRequest request) {
        Vehicle vehicle = vehicleRepository.findByIdAndCompanyId(vehicleId, companyId)
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy xe"));

        if (request.getIssuedOn() != null && request.getExpiresOn() != null
                && request.getExpiresOn().isBefore(request.getIssuedOn())) {
            throw ApplicationException.badRequest("Ngày hết hạn phải lớn hơn hoặc bằng ngày cấp");
        }

        VehicleDocument doc = vehicleDocumentRepository.findByVehicleIdAndDocumentType(vehicleId, type)
                .orElseGet(() -> {
                    VehicleDocument created = new VehicleDocument();
                    created.setVehicle(vehicle);
                    created.setDocumentType(type);
                    return created;
                });

        doc.setDocumentNumber(trimOrNull(request.getDocumentNumber()));
        doc.setIssuer(trimOrNull(request.getIssuer()));
        doc.setDescription(trimOrNull(request.getDescription()));
        doc.setIssuedOn(request.getIssuedOn());
        doc.setExpiresOn(request.getExpiresOn());
        doc = vehicleDocumentRepository.saveAndFlush(doc);

        return toDocumentResponse(doc);
    }

    private void upsertInspectionExpiry(Vehicle vehicle, LocalDate expiresOn) {
        VehicleDocument doc = vehicleDocumentRepository
                .findByVehicleIdAndDocumentType(vehicle.getId(), VehicleDocumentType.INSPECTION)
                .orElseGet(() -> {
                    VehicleDocument created = new VehicleDocument();
                    created.setVehicle(vehicle);
                    created.setDocumentType(VehicleDocumentType.INSPECTION);
                    return created;
                });
        doc.setExpiresOn(expiresOn);
        vehicleDocumentRepository.saveAndFlush(doc);
    }

    public VehicleDocumentResponse toDocumentResponse(VehicleDocument doc) {
        return VehicleDocumentResponse.builder()
                .id(doc.getId())
                .documentType(doc.getDocumentType())
                .documentNumber(doc.getDocumentNumber())
                .issuer(doc.getIssuer())
                .description(doc.getDescription())
                .issuedOn(doc.getIssuedOn())
                .expiresOn(doc.getExpiresOn())
                .status(computeDocumentStatus(doc.getIssuedOn(), doc.getExpiresOn()))
                .build();
    }

    public static VehicleDocumentStatus computeDocumentStatus(LocalDate issuedOn, LocalDate expiresOn) {
        if (expiresOn == null) {
            return VehicleDocumentStatus.UNKNOWN;
        }
        LocalDate today = LocalDate.now();
        if (issuedOn != null && issuedOn.isAfter(today)) {
            return VehicleDocumentStatus.NOT_YET_VALID;
        }
        if (expiresOn.isBefore(today)) {
            return VehicleDocumentStatus.EXPIRED;
        }
        return VehicleDocumentStatus.VALID;
    }

    public VehicleResponse toVehicleResponse(Vehicle v, LocalDate inspectionExpires, boolean hasLayout, long configuredSeats) {
        return VehicleResponse.builder()
                .id(v.getId())
                .companyId(v.getCompany().getId())
                .plateNumber(v.getPlateNormalized())
                .vehicleModel(v.getVehicleModel())
                .passengerCapacity(v.getPassengerCapacity())
                .vehicleType(v.getVehicleType())
                .manufacturingYear(v.getManufacturingYear())
                .fuelType(v.getFuelType())
                .color(v.getColor())
                .status(v.getStatus())
                .inspectionExpiresOn(inspectionExpires)
                .hasSeatLayout(hasLayout)
                .configuredSeatCount(configuredSeats)
                .createdAt(v.getCreatedAt())
                .build();
    }

    private VehicleSeatLayoutResponse toSeatLayoutResponse(SeatLayout layout, List<SeatLayoutSeat> seats) {
        return VehicleSeatLayoutResponse.builder()
                .id(layout.getId())
                .vehicleId(layout.getVehicle().getId())
                .name(layout.getName())
                .totalSeats(seats.size())
                .seats(seats.stream().map(s -> VehicleSeatLayoutResponse.SeatItem.builder()
                        .id(s.getId())
                        .seatCode(s.getSeatCode())
                        .rowNo(s.getRowNo())
                        .columnNo(s.getColumnNo())
                        .build()).toList())
                .build();
    }

    private String normalizePlate(String raw) {
        return raw.trim().toUpperCase().replaceAll("\\s+", "");
    }

    private String trimOrNull(String val) {
        return (val != null && !val.isBlank()) ? val.trim() : null;
    }
}
