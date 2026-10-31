package com.example.vivuviet.entity.company;

import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.common.BaseEntity;
import com.example.vivuviet.util.Enums.CompanyMemberStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;

@Entity
@Table(
        name = "company_members",
        uniqueConstraints = @UniqueConstraint(name = "uk_company_members_company_user", columnNames = {"company_id", "user_id"}),
        indexes = @Index(name = "ix_company_members_user_status", columnList = "user_id, status")
)
@Getter
@Setter
@NoArgsConstructor
public class CompanyMember extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private BusCompany company;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private UserAccount user;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private CompanyMemberStatus status = CompanyMemberStatus.ACTIVE;

    @Column(name = "joined_at")
    private OffsetDateTime joinedAt;
}
