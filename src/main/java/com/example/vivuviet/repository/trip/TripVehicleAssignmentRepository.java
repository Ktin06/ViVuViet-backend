package com.example.vivuviet.repository.trip;

import com.example.vivuviet.entity.trip.TripVehicleAssignment;
import com.example.vivuviet.util.Enums.VehicleAssignmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TripVehicleAssignmentRepository extends JpaRepository<TripVehicleAssignment, UUID> {

    @Query("""
            select a from TripVehicleAssignment a
            join fetch a.vehicle
            left join fetch a.assignedBy
            where a.trip.id = :tripId and a.status = 'ACTIVE'
            """)
    Optional<TripVehicleAssignment> findActiveByTripId(@Param("tripId") UUID tripId);

    @Query("""
            select a from TripVehicleAssignment a
            join fetch a.vehicle
            left join fetch a.assignedBy
            where a.trip.id in :tripIds and a.status = 'ACTIVE'
            """)
    List<TripVehicleAssignment> findAllActiveByTripIds(@Param("tripIds") Collection<UUID> tripIds);

    boolean existsByVehicleId(UUID vehicleId);

    /** Các chuyến đã mở bán hoặc đang chạy bằng xe này, tức các chuyến đã chép sơ đồ ghế của xe để bán vé. */
    @Query("""
            select t.tripCode from TripVehicleAssignment a
            join a.trip t
            where a.vehicle.id = :vehicleId
              and a.status = 'ACTIVE'
              and t.status in ('SCHEDULED', 'IN_PROGRESS')
            order by t.departureAt
            """)
    List<String> findPublishedTripCodesByVehicleId(@Param("vehicleId") UUID vehicleId);

    @Query("""
            select count(a) > 0 from TripVehicleAssignment a
            join a.trip t
            where a.vehicle.id = :vehicleId
              and a.status = :activeStatus
              and t.id <> :excludeTripId
              and t.status in ('SCHEDULED', 'IN_PROGRESS')
              and t.departureAt < :expectedArrivalAt
              and t.expectedArrivalAt > :departureAt
            """)
    boolean hasVehicleTimeConflict(
            @Param("vehicleId") UUID vehicleId,
            @Param("activeStatus") VehicleAssignmentStatus activeStatus,
            @Param("excludeTripId") UUID excludeTripId,
            @Param("departureAt") OffsetDateTime departureAt,
            @Param("expectedArrivalAt") OffsetDateTime expectedArrivalAt);

    void deleteByTripId(UUID tripId);
}
