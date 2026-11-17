package com.example.vivuviet.repository.vehicle;

import com.example.vivuviet.entity.vehicle.Vehicle;
import com.example.vivuviet.util.Enums.VehicleStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VehicleRepository extends JpaRepository<Vehicle, UUID> {

    @Query("""
            select v from Vehicle v
            where v.company.id = :companyId
              and (:status is null or v.status = :status)
              and (cast(:pattern as string) is null or lower(v.plateNormalized) like cast(:pattern as string) escape '!' or lower(v.vehicleModel) like cast(:pattern as string) escape '!')
            order by v.createdAt desc
            """)
    List<Vehicle> searchByCompany(
            @Param("companyId") UUID companyId,
            @Param("status") VehicleStatus status,
            @Param("pattern") String pattern);

    List<Vehicle> findAllByCompanyIdOrderByCreatedAtDesc(UUID companyId);

    Optional<Vehicle> findByIdAndCompanyId(UUID id, UUID companyId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from Vehicle v where v.id = :id and v.company.id = :companyId")
    Optional<Vehicle> findByIdAndCompanyIdForUpdate(@Param("id") UUID id, @Param("companyId") UUID companyId);

    boolean existsByCompanyIdAndPlateNormalized(UUID companyId, String plateNormalized);

    boolean existsByCompanyIdAndPlateNormalizedAndIdNot(UUID companyId, String plateNormalized, UUID id);
}
