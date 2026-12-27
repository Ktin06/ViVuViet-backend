package com.example.vivuviet.repository.company;

import com.example.vivuviet.entity.company.DriverProfile;
import com.example.vivuviet.util.Enums.DriverProfileStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DriverProfileRepository extends JpaRepository<DriverProfile, UUID> {

    @Query("""
            select dp from DriverProfile dp
            join fetch dp.membership cm
            join fetch cm.user u
            join fetch cm.company c
            where cm.company.id = :companyId and u.id = :userId
            """)
    Optional<DriverProfile> findByCompanyIdAndUserId(@Param("companyId") UUID companyId, @Param("userId") UUID userId);

    @Query("""
            select dp from DriverProfile dp
            join fetch dp.membership cm
            join fetch cm.user u
            join fetch cm.company c
            where u.id = :userId
              and dp.status = 'ACTIVE'
              and cm.status = 'ACTIVE'
              and c.status = 'ACTIVE'
            """)
    Optional<DriverProfile> findActiveByUserId(@Param("userId") UUID userId);

    /** Khóa dòng tài xế để việc kiểm tra trùng lịch của cùng một tài xế chạy tuần tự (BR-23). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select dp from DriverProfile dp where dp.id = :id")
    Optional<DriverProfile> lockById(@Param("id") UUID id);

    boolean existsByMembershipUserId(UUID userId);

    boolean existsByLicenseNumberIgnoreCase(String licenseNumber);

    boolean existsByLicenseNumberIgnoreCaseAndIdNot(String licenseNumber, UUID id);

    @Query(
            value = """
                    select dp from DriverProfile dp
                    join fetch dp.membership cm
                    join fetch cm.user u
                    join fetch cm.company c
                    where cm.company.id = :companyId
                      and (:status is null or dp.status = :status)
                      and (cast(:pattern as string) is null
                           or lower(u.fullName) like cast(:pattern as string) escape '!'
                           or lower(coalesce(u.phone, '')) like cast(:pattern as string) escape '!'
                           or lower(coalesce(u.email, '')) like cast(:pattern as string) escape '!'
                           or lower(dp.licenseNumber) like cast(:pattern as string) escape '!')
                    order by dp.createdAt desc
                    """,
            countQuery = """
                    select count(dp) from DriverProfile dp
                    join dp.membership cm
                    join cm.user u
                    where cm.company.id = :companyId
                      and (:status is null or dp.status = :status)
                      and (cast(:pattern as string) is null
                           or lower(u.fullName) like cast(:pattern as string) escape '!'
                           or lower(coalesce(u.phone, '')) like cast(:pattern as string) escape '!'
                           or lower(coalesce(u.email, '')) like cast(:pattern as string) escape '!'
                           or lower(dp.licenseNumber) like cast(:pattern as string) escape '!')
                    """
    )
    Page<DriverProfile> searchByCompany(
            @Param("companyId") UUID companyId,
            @Param("status") DriverProfileStatus status,
            @Param("pattern") String pattern,
            Pageable pageable);

    @Query("""
            select dp from DriverProfile dp
            join fetch dp.membership cm
            join fetch cm.user u
            where cm.company.id = :companyId
              and cm.status = 'ACTIVE'
              and dp.status = 'ACTIVE'
              and u.accountStatus = 'ACTIVE'
            order by u.fullName asc
            """)
    List<DriverProfile> findAllActiveByCompanyId(@Param("companyId") UUID companyId);
}
