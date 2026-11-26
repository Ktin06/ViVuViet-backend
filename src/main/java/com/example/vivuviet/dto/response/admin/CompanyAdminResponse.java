package com.example.vivuviet.dto.response.admin;

import com.example.vivuviet.util.Enums.CompanyMemberStatus;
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
public class CompanyAdminResponse {

    private UUID adminId;
    private UUID membershipId;
    private UUID companyId;
    private String companyName;
    private String fullName;
    private String phone;
    private String email;
    private CompanyMemberStatus status;
    private OffsetDateTime passwordResetAt;
    private OffsetDateTime createdAt;
}
