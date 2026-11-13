package com.example.vivuviet.repository.booking;

import com.example.vivuviet.entity.booking.Booking;
import com.example.vivuviet.util.Enums.BookingStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BookingRepository extends JpaRepository<Booking, UUID>, JpaSpecificationExecutor<Booking> {

    boolean existsByBookingCode(String bookingCode);

    long countByTripId(UUID tripId);

    @Query("""
            select b from Booking b
            join fetch b.trip t
            join fetch t.route r
            join fetch r.company c
            join fetch r.originArea
            join fetch r.destinationArea
            join fetch b.customer
            where b.id = :bookingId and b.customer.id = :customerId
            """)
    Optional<Booking> findByIdAndCustomerId(@Param("bookingId") UUID bookingId, @Param("customerId") UUID customerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Booking b join fetch b.trip t join fetch t.route r join fetch r.company where b.id = :bookingId and b.customer.id = :customerId")
    Optional<Booking> findByIdAndCustomerIdForUpdate(@Param("bookingId") UUID bookingId, @Param("customerId") UUID customerId);

    @Query("""
            select b from Booking b
            join fetch b.trip t
            join fetch t.route r
            join fetch r.company c
            join fetch r.originArea
            join fetch r.destinationArea
            join fetch b.customer
            left join fetch b.cancelledBy
            where b.id = :bookingId and r.company.id = :companyId
            """)
    Optional<Booking> findByIdAndCompanyId(@Param("bookingId") UUID bookingId, @Param("companyId") UUID companyId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Booking b join fetch b.trip t join fetch t.route r where b.id = :bookingId and r.company.id = :companyId")
    Optional<Booking> findByIdAndCompanyIdForUpdate(@Param("bookingId") UUID bookingId, @Param("companyId") UUID companyId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Booking b where b.trip.id = :tripId")
    List<Booking> findAllByTripIdForUpdate(@Param("tripId") UUID tripId);

    @Query("select b from Booking b where b.trip.id = :tripId and b.status = :status and b.holdExpiresAt <= :now")
    List<Booking> findExpiredHolds(
            @Param("tripId") UUID tripId,
            @Param("status") BookingStatus status,
            @Param("now") OffsetDateTime now);

    @Query(
            value = """
                    select b from Booking b
                    join fetch b.trip t
                    join fetch t.route r
                    join fetch r.company c
                    join fetch r.originArea
                    join fetch r.destinationArea
                    where b.customer.id = :customerId
                      and (:status is null or b.status = :status)
                      and (cast(:routeId as uuid) is null or r.id = :routeId)
                      and (cast(:pattern as string) is null
                           or lower(b.bookingCode) like cast(:pattern as string) escape '!'
                           or lower(t.tripCode) like cast(:pattern as string) escape '!'
                           or lower(r.name) like cast(:pattern as string) escape '!')
                    order by b.createdAt desc
                    """,
            countQuery = """
                    select count(b) from Booking b
                    join b.trip t
                    join t.route r
                    where b.customer.id = :customerId
                      and (:status is null or b.status = :status)
                      and (cast(:routeId as uuid) is null or r.id = :routeId)
                      and (cast(:pattern as string) is null
                           or lower(b.bookingCode) like cast(:pattern as string) escape '!'
                           or lower(t.tripCode) like cast(:pattern as string) escape '!'
                           or lower(r.name) like cast(:pattern as string) escape '!')
                    """
    )
    Page<Booking> searchByCustomer(
            @Param("customerId") UUID customerId,
            @Param("status") BookingStatus status,
            @Param("routeId") UUID routeId,
            @Param("pattern") String pattern,
            Pageable pageable);

    @Query("""
            select b from Booking b
            join fetch b.trip t
            join fetch t.route r
            join fetch r.company c
            join fetch r.originArea
            join fetch r.destinationArea
            where r.company.id = :companyId and b.customer.id = :customerId
            order by b.createdAt desc
            """)
    List<Booking> findAllByCompanyAndCustomer(@Param("companyId") UUID companyId, @Param("customerId") UUID customerId);

    @Query("""
            select b from Booking b
            join fetch b.customer
            where b.trip.id = :tripId
            order by b.createdAt desc
            """)
    List<Booking> findAllByTripIdWithCustomer(@Param("tripId") UUID tripId);
}
