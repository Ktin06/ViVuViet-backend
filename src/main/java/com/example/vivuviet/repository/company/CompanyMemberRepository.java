package com.example.vivuviet.repository.company;

import com.example.vivuviet.entity.company.CompanyMember;
import com.example.vivuviet.util.Enums.BusCompanyStatus;
import com.example.vivuviet.util.Enums.CompanyMemberRoleType;
import com.example.vivuviet.util.Enums.CompanyMemberStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CompanyMemberRepository extends JpaRepository<CompanyMember, UUID> {

    Optional<CompanyMember> findByCompanyIdAndUserId(UUID companyId, UUID userId);

    @Query("""
            select cm from CompanyMember cm
            join fetch cm.company c
            where cm.user.id = :userId
              and cm.status = :memberStatus
              and c.status = :companyStatus
            """)
    List<CompanyMember> findActiveMembershipsWithCompany(
            @Param("userId") UUID userId,
            @Param("memberStatus") CompanyMemberStatus memberStatus,
            @Param("companyStatus") BusCompanyStatus companyStatus);

    @Query("""
            select count(r) > 0 from CompanyMemberRole r
            join r.membership cm
            join cm.company c
            where cm.company.id = :companyId
              and cm.user.id = :userId
              and cm.status = 'ACTIVE'
              and c.status = 'ACTIVE'
              and r.id.role = :role
            """)
    boolean hasActiveRole(
            @Param("companyId") UUID companyId,
            @Param("userId") UUID userId,
            @Param("role") CompanyMemberRoleType role);

    @Query("""
            select cm from CompanyMemberRole r
            join r.membership cm
            join fetch cm.user u
            join fetch cm.company c
            where cm.company.id = :companyId
              and r.id.role = 'COMPANY_ADMIN'
              and (:status is null or cm.status = :status)
              and (cast(:pattern as string) is null
                   or lower(u.fullName) like cast(:pattern as string) escape '!'
                   or lower(coalesce(u.phone, '')) like cast(:pattern as string) escape '!'
                   or lower(coalesce(u.email, '')) like cast(:pattern as string) escape '!')
            order by cm.createdAt desc
            """)
    List<CompanyMember> findCompanyAdmins(
            @Param("companyId") UUID companyId,
            @Param("status") CompanyMemberStatus status,
            @Param("pattern") String pattern);

    @Query("""
            select cm from CompanyMemberRole r
            join r.membership cm
            join fetch cm.user u
            join fetch cm.company c
            where cm.company.id = :companyId
              and u.id = :userId
              and r.id.role = 'COMPANY_ADMIN'
            """)
    Optional<CompanyMember> findCompanyAdminByUserId(
            @Param("companyId") UUID companyId,
            @Param("userId") UUID userId);

    @Query("""
            select count(cm) from CompanyMemberRole r
            join r.membership cm
            where cm.company.id = :companyId
              and r.id.role = 'COMPANY_ADMIN'
              and cm.status = 'ACTIVE'
            """)
    long countActiveAdmins(@Param("companyId") UUID companyId);
}
