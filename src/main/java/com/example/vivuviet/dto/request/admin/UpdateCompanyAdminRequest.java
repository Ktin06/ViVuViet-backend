package com.example.vivuviet.dto.request.admin;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class UpdateCompanyAdminRequest {

    @Size(max = 120)
    private String fullName;

    @Size(max = 20)
    private String phone;

    @Email(message = "Email không hợp lệ")
    @Size(max = 255)
    private String email;
}
