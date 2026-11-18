package com.example.vivuviet.entity.trip;

import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.common.BaseEntity;
import com.example.vivuviet.entity.company.DriverProfile;
import com.example.vivuviet.util.Enums.DriverAssignmentStatus;
import com.example.vivuviet.util.Enums.DriverDutyRole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;

@Entity
@Table(
        name = "trip_driver_assignments",
        indexes = @Index(name = "ix_trip_driver_assignments_driver", columnList = "driver_profile_id, assignment_status")
)
@Getter
@Setter
@NoArgsConstructor
public class TripDriverAssignment extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trip_id", nullable = false)
    private Trip trip;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "driver_profile_id", nullable = false)
    private DriverProfile driverProfile;

    @Enumerated(EnumType.STRING)
    @Column(name = "duty_role", nullable = false, length = 20)
    private DriverDutyRole dutyRole = DriverDutyRole.PRIMARY;

    @Enumerated(EnumType.STRING)
    @Column(name = "assignment_status", nullable = false, length = 20)
    private DriverAssignmentStatus assignmentStatus = DriverAssignmentStatus.ASSIGNED;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_by")
    private UserAccount assignedBy;

    @Column(name = "assigned_at", nullable = false)
    private OffsetDateTime assignedAt;

    @Column(name = "accepted_at")
    private OffsetDateTime acceptedAt;

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;
}
