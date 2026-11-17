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
import com.example.vivuviet.util.Enums.VehicleDocumentType;
import com.example.vivuviet.util.Enums.VehicleStatus;

import java.util.UUID;

public interface VehicleService {

    VehicleListResponse listVehicles(UUID companyId, String q, VehicleStatus status);

    VehicleDetailResponse getVehicleDetail(UUID companyId, UUID vehicleId);

    VehicleResponse createVehicle(UUID companyId, CreateVehicleRequest request);

    VehicleResponse updateVehicle(UUID companyId, UUID vehicleId, UpdateVehicleRequest request);

    void deleteVehicle(UUID companyId, UUID vehicleId);

    VehicleSeatLayoutResponse configureSeats(UUID companyId, UUID vehicleId, ConfigureVehicleSeatsRequest request);

    VehicleDocumentResponse upsertDocument(UUID companyId, UUID vehicleId, VehicleDocumentType type, VehicleDocumentRequest request);
}
