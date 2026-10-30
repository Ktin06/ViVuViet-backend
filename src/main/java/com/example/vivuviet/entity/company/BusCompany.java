package com.example.vivuviet.entity.company;

import com.example.vivuviet.entity.common.BaseEntity;
import com.example.vivuviet.util.Enums.BusCompanyStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
        name = "bus_companies",
        uniqueConstraints = @UniqueConstraint(name = "uk_bus_companies_slug", columnNames = "slug")
)
@Getter
@Setter
@NoArgsConstructor
public class BusCompany extends BaseEntity {

    @Column(name = "name", nullable = false, length = 160)
    private String name;

    @Column(name = "slug", nullable = false, length = 100)
    private String slug;

    @Column(name = "hotline", length = 30)
    private String hotline;

    @Column(name = "timezone", nullable = false, length = 64)
    private String timezone = "Asia/Ho_Chi_Minh";

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private BusCompanyStatus status = BusCompanyStatus.ACTIVE;
}
