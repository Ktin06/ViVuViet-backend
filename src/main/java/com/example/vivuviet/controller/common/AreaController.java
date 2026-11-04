package com.example.vivuviet.controller.common;

import com.example.vivuviet.dto.response.BaseResponse;
import com.example.vivuviet.dto.response.route.AreaResponse;
import com.example.vivuviet.service.route.AreaService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/areas")
@RequiredArgsConstructor
public class AreaController {

    private final AreaService areaService;

    @GetMapping
    public BaseResponse<List<AreaResponse>> getAreas(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) UUID parentId,
            @RequestParam(required = false) String type
    ) {
        return BaseResponse.ok(areaService.searchAreas(keyword, parentId, type));
    }
}
