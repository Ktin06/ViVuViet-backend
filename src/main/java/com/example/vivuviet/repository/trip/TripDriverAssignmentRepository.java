package com.example.vivuviet.repository.trip;

import com.example.vivuviet.entity.trip.TripDriverAssignment;
import com.example.vivuviet.util.Enums.DriverDutyRole;
import com.example.vivuviet.util.Enums.TripStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TripDriverAssignmentRepository extends JpaRepository<TripDriverAssignment, UUID> {

    @Query("""
            select a from TripDriverAssignment a
            join fetch a.driverProfile dp
            join fetch dp.membership cm
            join fetch cm.user
            left join fetch a.assignedBy
            where a.trip.id = :tripId
              and a.dutyRole = :dutyRole
              and a.assignmentStatus not in ('REJECTED', 'REPLACED')
            """)
    Optional<TripDriverAssignment> findActiveByTripIdAndDutyRole(
            @Param("tripId") UUID tripId,
            @Param("dutyRole") DriverDutyRole dutyRole);

    @Query("""
            select a from TripDriverAssignment a
            join fetch a.driverProfile dp
            join fetch dp.membership cm
            join fetch cm.user
            left join fetch a.assignedBy
            where a.trip.id in :tripIds
              and a.dutyRole = 'PRIMARY'
              and a.assignmentStatus not in ('REJECTED', 'REPLACED')
            """)
    List<TripDriverAssignment> findAllActivePrimaryByTripIds(@Param("tripIds") Collection<UUID> tripIds);

    @Query("""
            select count(a) > 0 from TripDriverAssignment a
            join a.trip t
            where a.driverProfile.id = :driverProfileId
              and a.assignmentStatus not in ('REJECTED', 'REPLACED')
              and t.id <> :excludeTripId
              and t.status in ('SCHEDULED', 'IN_PROGRESS')
              and t.departureAt < :expectedArrivalAt
              and t.expectedArrivalAt > :departureAt
            """)
    boolean hasDriverTimeConflict(
            @Param("driverProfileId") UUID driverProfileId,
            @Param("excludeTripId") UUID excludeTripId,
            @Param("departureAt") OffsetDateTime departureAt,
            @Param("expectedArrivalAt") OffsetDateTime expectedArrivalAt);

    @Query(
            value = """
                    select a from TripDriverAssignment a
                    join fetch a.trip t
                    join fetch t.route r
                    join fetch r.originArea
                    join fetch r.destinationArea
                    where a.driverProfile.id = :driverProfileId
                      and a.assignmentStatus not in ('REJECTED', 'REPLACED')
                    order by t.departureAt desc
                    """,
            countQuery = """
                    select count(a) from TripDriverAssignment a
                    where a.driverProfile.id = :driverProfileId
                      and a.assignmentStatus not in ('REJECTED', 'REPLACED')
                    """
    )
    Page<TripDriverAssignment> findRecentTripsByDriverProfileId(
            @Param("driverProfileId") UUID driverProfileId,
            Pageable pageable);

    @Query("""
            select a from TripDriverAssignment a
            join fetch a.trip t
            join fetch t.route r
            join fetch r.company
            join fetch r.originArea
            join fetch r.destinationArea
            where a.driverProfile.id = :driverProfileId
              and a.assignmentStatus not in ('REJECTED', 'REPLACED')
              and (cast(:fromAt as OffsetDateTime) is null or t.departureAt >= :fromAt)
              and (cast(:toAt as OffsetDateTime) is null or t.departureAt < :toAt)
              and (:status is null or t.status = :status)
            order by t.departureAt asc
            """)
    List<TripDriverAssignment> findDriverSchedule(
            @Param("driverProfileId") UUID driverProfileId,
            @Param("fromAt") OffsetDateTime fromAt,
            @Param("toAt") OffsetDateTime toAt,
            @Param("status") TripStatus status);

    @Query("""
            select a from TripDriverAssignment a
            join fetch a.trip t
            join fetch t.route r
            join fetch r.company
            join fetch r.originArea
            join fetch r.destinationArea
            join fetch a.driverProfile dp
            join fetch dp.membership cm
            join fetch cm.user
            where t.id = :tripId
              and dp.id = :driverProfileId
              and a.assignmentStatus not in ('REJECTED', 'REPLACED')
            """)
    Optional<TripDriverAssignment> findActiveForDriverAndTrip(
            @Param("driverProfileId") UUID driverProfileId,
            @Param("tripId") UUID tripId);

    @Query("""
            select a.driverProfile.id as driverProfileId, count(a.id) as tripCount
            from TripDriverAssignment a
            join a.trip t
            where a.driverProfile.id in :profileIds
              and a.assignmentStatus not in ('REJECTED', 'REPLACED')
              and t.status in ('SCHEDULED', 'IN_PROGRESS', 'COMPLETED')
              and t.departureAt >= :since
            group by a.driverProfile.id
            """)
    List<DriverTripCountProjection> countRecentTripsByProfiles(
            @Param("profileIds") Collection<UUID> profileIds,
            @Param("since") OffsetDateTime since);

    void deleteByTripId(UUID tripId);

    interface DriverTripCountProjection {
        UUID getDriverProfileId();
        long getTripCount();
    }
}
