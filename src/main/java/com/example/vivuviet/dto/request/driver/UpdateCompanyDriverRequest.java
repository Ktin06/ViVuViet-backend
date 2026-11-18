package com.example.vivuviet.dto.request.driver;

import com.example.vivuviet.util.Enums.LicenseClass;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
public class UpdateCompanyDriverRequest {

    @Size(max = 120)
    private String fullName;

    @Size(max = 20)
    private String phone;

    @Email(message = "Email không hợp lệ")
    @Size(max = 255)
    private String email;

    @Size(max = 50)
    private String employeeCode;

    @Size(max = 50)
    private String licenseNumber;

    private LicenseClass licenseClass;

    private LocalDate licenseExpiresOn;
}
