package com.example.vivuviet.repository.trip;

import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.util.Enums.TripSalesStatus;
import com.example.vivuviet.util.Enums.TripStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TripRepository extends JpaRepository<Trip, UUID> {

    @Query("""
            select t from Trip t
            join fetch t.route r
            join fetch r.company c
            join fetch r.originArea
            join fetch r.destinationArea
            where r.company.id = :companyId
              and (:status is null or t.status = :status)
              and (cast(:routeId as uuid) is null or r.id = :routeId)
              and (cast(:fromAt as OffsetDateTime) is null or t.departureAt >= :fromAt)
              and (cast(:toAt as OffsetDateTime) is null or t.departureAt < :toAt)
            order by t.departureAt desc
            """)
    List<Trip> findCompanyTrips(
            @Param("companyId") UUID companyId,
            @Param("status") TripStatus status,
            @Param("routeId") UUID routeId,
            @Param("fromAt") OffsetDateTime fromAt,
            @Param("toAt") OffsetDateTime toAt);

    @Query("""
            select t from Trip t
            join fetch t.route r
            join fetch r.company c
            join fetch r.originArea
            join fetch r.destinationArea
            where t.id = :tripId and r.company.id = :companyId
            """)
    Optional<Trip> findByIdAndCompanyId(@Param("tripId") UUID tripId, @Param("companyId") UUID companyId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Trip t join fetch t.route r join fetch r.company where t.id = :tripId and r.company.id = :companyId")
    Optional<Trip> findByIdAndCompanyIdForUpdate(@Param("tripId") UUID tripId, @Param("companyId") UUID companyId);

    /** Khóa chuyến cho tài xế đang được phân công; người không được phân công không khóa được chuyến. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select t from Trip t
            where t.id = :tripId
              and exists (
                  select a.id from TripDriverAssignment a
                  where a.trip.id = t.id
                    and a.driverProfile.id = :driverProfileId
                    and a.assignmentStatus not in ('REJECTED', 'REPLACED'))
            """)
    Optional<Trip> findAssignedTripForUpdate(
            @Param("tripId") UUID tripId, @Param("driverProfileId") UUID driverProfileId);

    @Query("""
            select count(t) > 0 from Trip t
            where t.route.company.id = :companyId
              and lower(t.tripCode) = lower(:tripCode)
            """)
    boolean existsByCompanyAndTripCode(@Param("companyId") UUID companyId, @Param("tripCode") String tripCode);

    @Query("""
            select count(t) > 0 from Trip t
            where t.route.company.id = :companyId
              and lower(t.tripCode) = lower(:tripCode)
              and t.id <> :excludeTripId
            """)
    boolean existsByCompanyAndTripCodeExcluding(
            @Param("companyId") UUID companyId,
            @Param("tripCode") String tripCode,
            @Param("excludeTripId") UUID excludeTripId);

    @Query("""
            select t from Trip t
            join fetch t.route r
            join fetch r.company c
            join fetch r.originArea
            join fetch r.destinationArea
            where t.status = :status
              and t.salesStatus = :salesStatus
              and c.status = 'ACTIVE'
              and r.originArea.id = :originAreaId
              and r.destinationArea.id = :destinationAreaId
              and t.departureAt >= :dayStart
              and t.departureAt < :dayEnd
              and t.bookingCutoffAt > :now
            order by t.departureAt asc
            """)
    List<Trip> searchPublicTrips(
            @Param("status") TripStatus status,
            @Param("salesStatus") TripSalesStatus salesStatus,
            @Param("originAreaId") UUID originAreaId,
            @Param("destinationAreaId") UUID destinationAreaId,
            @Param("dayStart") OffsetDateTime dayStart,
            @Param("dayEnd") OffsetDateTime dayEnd,
            @Param("now") OffsetDateTime now);

    @Query("""
            select t from Trip t
            join fetch t.route r
            join fetch r.company c
            join fetch r.originArea
            join fetch r.destinationArea
            where t.id = :tripId
              and t.status = 'SCHEDULED'
              and t.salesStatus = 'OPEN'
              and c.status = 'ACTIVE'
            """)
    Optional<Trip> findPublishedTripById(@Param("tripId") UUID tripId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select t from Trip t
            join fetch t.route r
            join fetch r.company c
            where t.id = :tripId
              and t.status = 'SCHEDULED'
              and t.salesStatus = 'OPEN'
              and c.status = 'ACTIVE'
            """)
    Optional<Trip> findPublishedTripByIdForUpdate(@Param("tripId") UUID tripId);
}
