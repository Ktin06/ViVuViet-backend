package com.example.vivuviet.dto.request.auth;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class LoginRequest {

    @NotBlank(message = "Vui lòng nhập số điện thoại hoặc email")
    private String identifier;

    @NotBlank(message = "Vui lòng nhập mật khẩu")
    private String password;
}
