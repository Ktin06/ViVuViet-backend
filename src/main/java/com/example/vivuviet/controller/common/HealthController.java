package com.example.vivuviet.controller.common;

import com.example.vivuviet.dto.response.BaseResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.OffsetDateTime;
import java.util.Map;

@RestController
public class HealthController {

    @GetMapping("/health")
    public BaseResponse<Map<String, Object>> health() {
        return BaseResponse.ok(Map.of(
                "status", "UP",
                "timestamp", OffsetDateTime.now().toString()
        ));
    }
}
