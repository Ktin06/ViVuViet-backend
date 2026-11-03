package com.example.vivuviet.repository.route;

import com.example.vivuviet.entity.route.Area;
import com.example.vivuviet.util.Enums.AreaStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AreaRepository extends JpaRepository<Area, UUID> {

    Optional<Area> findByCode(String code);

    Optional<Area> findByIdAndStatus(UUID id, AreaStatus status);

    @Query("""
            select a from Area a
            where a.status = 'ACTIVE'
              and (cast(:parentId as uuid) is null or a.parent.id = :parentId)
              and (cast(:areaType as string) is null or upper(a.areaType) = upper(cast(:areaType as string)))
              and (cast(:pattern as string) is null or lower(a.name) like cast(:pattern as string) escape '!' or lower(a.code) like cast(:pattern as string) escape '!')
            order by a.name asc
            """)
    List<Area> searchActive(
            @Param("parentId") UUID parentId,
            @Param("areaType") String areaType,
            @Param("pattern") String pattern);
}
