package com.example.vivuviet.dto.request.driver;

import com.example.vivuviet.util.Enums.DriverAssignmentStatus;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class UpdateAssignmentStatusRequest {

    @NotNull(message = "Trạng thái phân công không được để trống")
    private DriverAssignmentStatus status;
}
