package com.example.vivuviet.dto.request.trip;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class ResolveIncidentRequest {

    @NotBlank(message = "Vui lòng chọn biện pháp thực tế đã thực hiện")
    @Size(max = 255)
    private String actualAction;

    @NotBlank(message = "Vui lòng ghi nhận kết quả xử lý")
    @Size(max = 2000)
    private String resolutionNote;
}
