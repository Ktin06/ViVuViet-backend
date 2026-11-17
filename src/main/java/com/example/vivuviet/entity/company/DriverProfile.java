package com.example.vivuviet.entity.company;

import com.example.vivuviet.entity.common.BaseEntity;
import com.example.vivuviet.util.Enums.DriverProfileStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Entity
@Table(
        name = "driver_profiles",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_driver_profiles_membership", columnNames = "membership_id"),
                @UniqueConstraint(name = "uk_driver_profiles_license_number", columnNames = "license_number")
        }
)
@Getter
@Setter
@NoArgsConstructor
public class DriverProfile extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "membership_id", nullable = false)
    private CompanyMember membership;

    @Column(name = "employee_code", length = 50)
    private String employeeCode;

    @Column(name = "license_number", nullable = false, length = 50)
    private String licenseNumber;

    @Column(name = "license_class", nullable = false, length = 30)
    private String licenseClass;

    @Column(name = "license_expires_on", nullable = false)
    private LocalDate licenseExpiresOn;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private DriverProfileStatus status = DriverProfileStatus.ACTIVE;

    @Column(name = "status_note", length = 500)
    private String statusNote;
}
