package com.example.vivuviet.service.route;

import com.example.vivuviet.dto.response.route.AreaResponse;

import java.util.List;
import java.util.UUID;

public interface AreaService {

    List<AreaResponse> searchAreas(String keyword, UUID parentId, String type);
}
