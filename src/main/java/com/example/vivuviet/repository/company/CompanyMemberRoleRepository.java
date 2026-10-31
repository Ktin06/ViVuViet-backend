package com.example.vivuviet.repository.company;

import com.example.vivuviet.entity.company.CompanyMemberRole;
import com.example.vivuviet.util.Enums.CompanyMemberRoleType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface CompanyMemberRoleRepository extends JpaRepository<CompanyMemberRole, CompanyMemberRole.Id> {

    @Query("select r from CompanyMemberRole r where r.id.membershipId in :membershipIds")
    List<CompanyMemberRole> findAllByMembershipIds(@Param("membershipIds") Collection<UUID> membershipIds);

    @Query("""
            select r from CompanyMemberRole r
            join fetch r.membership cm
            join fetch cm.company c
            where cm.user.id = :userId
              and cm.status = 'ACTIVE'
              and c.status = 'ACTIVE'
            """)
    List<CompanyMemberRole> findAllActiveRolesByUserId(@Param("userId") UUID userId);

    boolean existsByIdMembershipIdAndIdRole(UUID membershipId, CompanyMemberRoleType role);
}
