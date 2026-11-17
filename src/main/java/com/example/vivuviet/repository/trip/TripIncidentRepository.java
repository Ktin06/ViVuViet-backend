package com.example.vivuviet.repository.trip;

import com.example.vivuviet.entity.trip.TripIncident;
import com.example.vivuviet.util.Enums.IncidentStatus;
import com.example.vivuviet.util.Enums.IncidentType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TripIncidentRepository extends JpaRepository<TripIncident, UUID> {

    long countByTripId(UUID tripId);

    List<TripIncident> findAllByTripIdOrderByOpenedAtDesc(UUID tripId);

    @Query("""
            select i from TripIncident i
            join fetch i.trip t
            join fetch i.reportedBy
            left join fetch i.assignedTo
            left join fetch i.resolvedBy
            where t.id in :tripIds
            order by i.openedAt desc
            """)
    List<TripIncident> findAllByTripIdsWithUsers(@Param("tripIds") Collection<UUID> tripIds);

    @Query("""
            select i from TripIncident i
            join fetch i.trip t
            join fetch t.route r
            join fetch i.reportedBy
            left join fetch i.assignedTo
            left join fetch i.resolvedBy
            where i.id = :incidentId
              and t.id = :tripId
              and r.company.id = :companyId
            """)
    Optional<TripIncident> findByIdAndTripIdAndCompanyId(
            @Param("incidentId") UUID incidentId,
            @Param("tripId") UUID tripId,
            @Param("companyId") UUID companyId);

    @Query("""
            select i from TripIncident i
            join fetch i.trip t
            join fetch t.route r
            join fetch i.reportedBy
            left join fetch i.assignedTo
            left join fetch i.resolvedBy
            where r.company.id = :companyId
              and (:status is null or i.status = :status)
              and (cast(:tripId as uuid) is null or t.id = :tripId)
              and (:type is null or i.incidentType = :type)
            order by i.openedAt desc
            """)
    List<TripIncident> searchByCompany(
            @Param("companyId") UUID companyId,
            @Param("status") IncidentStatus status,
            @Param("tripId") UUID tripId,
            @Param("type") IncidentType type);

    @Query("""
            select i from TripIncident i
            join fetch i.trip t
            join fetch i.reportedBy u
            where t.route.company.id = :companyId
              and i.status in :statuses
            order by i.openedAt desc
            """)
    List<TripIncident> findOpenByCompanyId(
            @Param("companyId") UUID companyId,
            @Param("statuses") Collection<IncidentStatus> statuses);
}
