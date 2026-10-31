package com.example.vivuviet.dto.response.auth;

import com.example.vivuviet.util.Enums.UserAccountStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MeResponse {

    private UUID id;
    private String fullName;
    private String phone;
    private String email;
    private UserAccountStatus accountStatus;
    private OffsetDateTime createdAt;
    private List<String> authorities;
    private List<MyCompanyResponse> companies;
}
