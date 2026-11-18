package com.example.vivuviet.repository.vehicle;

import com.example.vivuviet.entity.vehicle.VehicleDocument;
import com.example.vivuviet.util.Enums.VehicleDocumentType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VehicleDocumentRepository extends JpaRepository<VehicleDocument, UUID> {

    List<VehicleDocument> findAllByVehicleIdOrderByDocumentTypeAsc(UUID vehicleId);

    Optional<VehicleDocument> findByVehicleIdAndDocumentType(UUID vehicleId, VehicleDocumentType documentType);

    List<VehicleDocument> findAllByVehicleIdInAndDocumentType(Collection<UUID> vehicleIds, VehicleDocumentType documentType);
}
