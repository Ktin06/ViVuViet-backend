package com.example.vivuviet.dto.request.admin;

import com.example.vivuviet.util.Enums.CompanyMemberStatus;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class UpdateCompanyAdminStatusRequest {

    @NotNull(message = "Trạng thái không được để trống")
    private CompanyMemberStatus status;
}
