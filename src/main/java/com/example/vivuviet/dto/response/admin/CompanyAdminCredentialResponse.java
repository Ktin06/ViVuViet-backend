package com.example.vivuviet.dto.response.admin;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyAdminCredentialResponse {

    private CompanyAdminResponse admin;
    private String temporaryPassword;
}
