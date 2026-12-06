package com.example.vivuviet.repository.route;

import com.example.vivuviet.entity.route.Route;
import com.example.vivuviet.util.Enums.RouteStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RouteRepository extends JpaRepository<Route, UUID> {

    @Query("""
            select r from Route r
            join fetch r.originArea
            join fetch r.destinationArea
            join fetch r.company
            where r.company.id = :companyId
              and (:status is null or r.status = :status)
              and (cast(:pattern as string) is null or lower(r.name) like cast(:pattern as string) escape '!' or lower(r.code) like cast(:pattern as string) escape '!')
            order by r.createdAt desc
            """)
    List<Route> findAllByCompanyWithAreas(
            @Param("companyId") UUID companyId,
            @Param("status") RouteStatus status,
            @Param("pattern") String pattern);

    @Query("""
            select r from Route r
            join fetch r.originArea
            join fetch r.destinationArea
            join fetch r.company
            where r.id = :routeId and r.company.id = :companyId
            """)
    Optional<Route> findByIdAndCompanyIdWithAreas(@Param("routeId") UUID routeId, @Param("companyId") UUID companyId);

    boolean existsByCompanyIdAndCodeIgnoreCase(UUID companyId, String code);

    boolean existsByCompanyIdAndCodeIgnoreCaseAndIdNot(UUID companyId, String code, UUID id);

    @Query("select t.route.id as routeId, count(t.id) as tripCount from Trip t where t.route.company.id = :companyId group by t.route.id")
    List<RouteTripCountProjection> countTripsByCompany(@Param("companyId") UUID companyId);

    interface RouteTripCountProjection {
        UUID getRouteId();
        long getTripCount();
    }
}
