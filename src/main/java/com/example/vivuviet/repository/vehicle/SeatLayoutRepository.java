package com.example.vivuviet.repository.vehicle;

import com.example.vivuviet.entity.vehicle.SeatLayout;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SeatLayoutRepository extends JpaRepository<SeatLayout, UUID> {

    Optional<SeatLayout> findByVehicleId(UUID vehicleId);

    List<SeatLayout> findAllByVehicleIdIn(Collection<UUID> vehicleIds);
}
