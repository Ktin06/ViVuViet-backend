package com.example.vivuviet.dto.request.driver;

import com.example.vivuviet.util.Enums.IncidentType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class CreateIncidentRequest {

    @NotNull(message = "Loại sự cố không được để trống")
    private IncidentType type;

    @NotBlank(message = "Mô tả sự cố không được để trống")
    @Size(max = 2000)
    private String description;
}
