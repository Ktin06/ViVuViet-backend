package com.example.vivuviet.entity.route;

import com.example.vivuviet.entity.common.BaseEntity;
import com.example.vivuviet.util.Enums.AreaStatus;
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

@Entity
@Table(
        name = "areas",
        uniqueConstraints = @UniqueConstraint(name = "uk_areas_code", columnNames = "code"),
        indexes = @Index(name = "ix_areas_parent_status", columnList = "parent_id, status")
)
@Getter
@Setter
@NoArgsConstructor
public class Area extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id")
    private Area parent;

    @Column(name = "code", nullable = false, length = 50)
    private String code;

    @Column(name = "name", nullable = false, length = 160)
    private String name;

    @Column(name = "area_type", nullable = false, length = 30)
    private String areaType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private AreaStatus status = AreaStatus.ACTIVE;
}
