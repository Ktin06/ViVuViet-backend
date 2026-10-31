package com.example.vivuviet.dto.request.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class UpdateProfileRequest {

    @Size(max = 120)
    private String fullName;

    @Email(message = "Email không đúng định dạng")
    @Size(max = 255)
    private String email;

    @Size(max = 20)
    private String phone;
}
