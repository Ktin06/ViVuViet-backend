package com.example.vivuviet.dto.request.driver;

import com.example.vivuviet.util.Enums.LicenseClass;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
public class CreateCompanyDriverRequest {

    @NotBlank(message = "Họ tên tài xế không được để trống")
    @Size(max = 120)
    private String fullName;

    @NotBlank(message = "Số điện thoại không được để trống")
    @Size(max = 20)
    private String phone;

    @Email(message = "Email không hợp lệ")
    @Size(max = 255)
    private String email;

    @Size(max = 50)
    private String employeeCode;

    @NotBlank(message = "Số giấy phép lái xe không được để trống")
    @Size(max = 50)
    private String licenseNumber;

    @NotNull(message = "Hạng GPLX không được để trống")
    private LicenseClass licenseClass;

    @NotNull(message = "Ngày hết hạn GPLX không được để trống")
    private LocalDate licenseExpiresOn;
}
