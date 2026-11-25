package com.example.vivuviet.dto.response.admin;

import com.example.vivuviet.dto.response.PageResponse;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyAdminListResponse {

    private PageResponse<CompanyAdminResponse> page;
    private Summary summary;

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Summary {
        private long total;
        private long active;
        private long suspended;
    }
}
