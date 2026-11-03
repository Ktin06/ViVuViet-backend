package com.example.vivuviet.service.route.impl;

import com.example.vivuviet.dto.response.route.AreaResponse;
import com.example.vivuviet.entity.route.Area;
import com.example.vivuviet.repository.route.AreaRepository;
import com.example.vivuviet.service.route.AreaService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AreaServiceImpl implements AreaService {

    private final AreaRepository areaRepository;

    @Override
    @Transactional(readOnly = true)
    public List<AreaResponse> searchAreas(String keyword, UUID parentId, String type) {
        String pattern = StringUtils.hasText(keyword)
                ? "%" + keyword.trim().toLowerCase(Locale.ROOT)
                .replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%"
                : null;
        String cleanType = StringUtils.hasText(type) ? type.trim() : null;
        return areaRepository.searchActive(parentId, cleanType, pattern).stream()
                .map(this::toResponse)
                .toList();
    }

    private AreaResponse toResponse(Area area) {
        return AreaResponse.builder()
                .id(area.getId())
                .parentId(area.getParent() != null ? area.getParent().getId() : null)
                .code(area.getCode())
                .name(area.getName())
                .type(area.getAreaType())
                .build();
    }
}
