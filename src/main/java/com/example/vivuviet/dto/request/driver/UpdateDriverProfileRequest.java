package com.example.vivuviet.dto.request.driver;

import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
public class UpdateDriverProfileRequest {

    @Size(max = 50)
    private String employeeCode;

    // Restricted fields: if sent by driver, service returns 403 Forbidden
    private String licenseNumber;
    private String licenseClass;
    private LocalDate licenseExpiresOn;
}
