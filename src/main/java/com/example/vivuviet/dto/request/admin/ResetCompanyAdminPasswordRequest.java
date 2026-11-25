package com.example.vivuviet.dto.request.admin;

import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class ResetCompanyAdminPasswordRequest {

    @Size(max = 500)
    private String note;
}
