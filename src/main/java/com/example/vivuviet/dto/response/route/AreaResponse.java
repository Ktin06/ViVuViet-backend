package com.example.vivuviet.dto.response.route;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AreaResponse {

    private UUID id;
    private UUID parentId;
    private String code;
    private String name;
    private String type;
}
