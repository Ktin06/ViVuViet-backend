package com.example.vivuviet.dto.request.trip;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
public class StartIncidentHandlingRequest {

    @NotNull(message = "Vui lòng chọn người phụ trách xử lý sự cố")
    private UUID assignedToUserId;

    @NotBlank(message = "Vui lòng nhập biện pháp dự kiến")
    @Size(max = 255)
    private String plannedAction;

    @Size(max = 1000)
    private String handlingNote;
}
