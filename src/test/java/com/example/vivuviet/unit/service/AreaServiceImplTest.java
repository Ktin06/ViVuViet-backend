package com.example.vivuviet.unit.service;

import com.example.vivuviet.dto.response.route.AreaResponse;
import com.example.vivuviet.entity.route.Area;
import com.example.vivuviet.repository.route.AreaRepository;
import com.example.vivuviet.service.route.impl.AreaServiceImpl;
import com.example.vivuviet.util.Enums.AreaStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AreaServiceImplTest {

    @Mock private AreaRepository areaRepository;
    @InjectMocks private AreaServiceImpl areaService;

    @Test
    void searchAreas_escapesLikeWildcardsAndMapsHierarchy() {
        Area parent = new Area();
        parent.setId(UUID.randomUUID());
        parent.setCode("VN");

        Area child = new Area();
        child.setId(UUID.randomUUID());
        child.setParent(parent);
        child.setCode("HN");
        child.setName("Hà Nội");
        child.setAreaType("PROVINCE");
        child.setStatus(AreaStatus.ACTIVE);

        when(areaRepository.searchActive(parent.getId(), "PROVINCE", "%hà!_nội!%%"))
                .thenReturn(List.of(child));

        List<AreaResponse> res = areaService.searchAreas("  Hà_Nội%  ", parent.getId(), " PROVINCE ");

        assertThat(res).hasSize(1);
        assertThat(res.get(0).getCode()).isEqualTo("HN");
        assertThat(res.get(0).getParentId()).isEqualTo(parent.getId());
    }

    @Test
    void searchAreas_blankKeywordAndType_passesNullFilters() {
        when(areaRepository.searchActive(null, null, null)).thenReturn(List.of());
        List<AreaResponse> res = areaService.searchAreas("   ", null, "");
        assertThat(res).isEmpty();
        verify(areaRepository).searchActive(null, null, null);
    }

    @Test
    void searchAreas_rootAreaWithoutParent_setsParentIdNull() {
        Area root = new Area();
        root.setId(UUID.randomUUID());
        root.setCode("HCM");
        root.setName("TP. Hồ Chí Minh");
        root.setAreaType("CITY");

        when(areaRepository.searchActive(null, null, null)).thenReturn(List.of(root));
        List<AreaResponse> res = areaService.searchAreas(null, null, null);
        assertThat(res).hasSize(1);
        assertThat(res.get(0).getParentId()).isNull();
    }
}
