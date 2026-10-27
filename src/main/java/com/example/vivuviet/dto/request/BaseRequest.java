package com.example.vivuviet.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class BaseRequest<T> {

    @Valid
    @NotNull(message = "wsRequest không được để trống")
    private T wsRequest;
}
