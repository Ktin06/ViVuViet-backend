package com.example.vivuviet.dto.response.auth;

import com.example.vivuviet.util.Enums.BusCompanyStatus;
import com.example.vivuviet.util.Enums.CompanyMemberRoleType;
import com.example.vivuviet.util.Enums.CompanyMemberStatus;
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
public class MyCompanyResponse {

    private UUID companyId;
    private String companyName;
    private String companySlug;
    private String hotline;
    private String timezone;
    private BusCompanyStatus companyStatus;
    private CompanyMemberStatus membershipStatus;
    private OffsetDateTime joinedAt;
    private List<CompanyMemberRoleType> roles;
}
