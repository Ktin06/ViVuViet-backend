package com.example.vivuviet.dto.response.driver;

import com.example.vivuviet.util.Enums.CompanyDriverStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyDriverResponse {

    private UUID driverId;
    private UUID driverProfileId;
    private UUID companyId;
    private String companyName;
    private String fullName;
    private String phone;
    private String email;
    private String employeeCode;
    private String licenseNumber;
    private String licenseClass;
    private LocalDate licenseExpiresOn;
    private CompanyDriverStatus status;
    private String statusNote;
    private long tripCount30Days;
    private OffsetDateTime passwordResetAt;
    private OffsetDateTime createdAt;
}
