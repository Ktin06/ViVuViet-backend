package com.example.vivuviet.dto.response.driver;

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
public class CompanyDriverCredentialResponse {

    private CompanyDriverResponse driver;
    private String temporaryPassword;
}
