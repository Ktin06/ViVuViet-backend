package com.example.vivuviet.dto.response.auth;

import com.example.vivuviet.util.Enums.UserAccountStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProfileResponse {

    private UUID id;
    private String fullName;
    private String email;
    private String phone;
    private UserAccountStatus accountStatus;
    private OffsetDateTime phoneVerifiedAt;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
