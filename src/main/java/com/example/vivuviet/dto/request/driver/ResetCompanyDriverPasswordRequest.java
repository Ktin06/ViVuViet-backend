package com.example.vivuviet.dto.request.driver;

import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class ResetCompanyDriverPasswordRequest {

    @Size(max = 500)
    private String note;
}
