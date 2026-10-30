package com.example.vivuviet.entity.company;

import com.example.vivuviet.util.Enums.CompanyMemberRoleType;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.io.Serializable;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "company_member_roles")
@Getter
@Setter
@NoArgsConstructor
public class CompanyMemberRole {

    @EmbeddedId
    private Id id = new Id();

    @MapsId("membershipId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "membership_id", nullable = false)
    private CompanyMember membership;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    public CompanyMemberRole(CompanyMember membership, CompanyMemberRoleType role) {
        this.membership = membership;
        this.id = new Id(membership.getId(), role);
    }

    public CompanyMemberRoleType getRole() {
        return id != null ? id.getRole() : null;
    }

    @Embeddable
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @EqualsAndHashCode
    public static class Id implements Serializable {

        @Column(name = "membership_id", nullable = false)
        private UUID membershipId;

        @Enumerated(EnumType.STRING)
        @Column(name = "role", nullable = false, length = 30)
        private CompanyMemberRoleType role;
    }
}
