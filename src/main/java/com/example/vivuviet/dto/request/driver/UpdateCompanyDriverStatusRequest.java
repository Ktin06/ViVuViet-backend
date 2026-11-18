package com.example.vivuviet.dto.request.driver;

import com.example.vivuviet.util.Enums.CompanyDriverStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class UpdateCompanyDriverStatusRequest {

    @NotNull(message = "Trạng thái không được để trống")
    private CompanyDriverStatus status;

    @Size(max = 500)
    private String note;
}
