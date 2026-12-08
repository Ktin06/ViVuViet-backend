package com.example.vivuviet.dto.response;

import com.example.vivuviet.exception.ApplicationCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Standard API response envelope returning status {@code code}, {@code message}, and {@code wsResponse}.
 */
@Getter
@Setter
@NoArgsConstructor
public class BaseResponse<T> {

    private int code;
    private String message;
    private T wsResponse;

    public BaseResponse(int code, String message, T wsResponse) {
        this.code = code;
        this.message = message;
        this.wsResponse = wsResponse;
    }

    public static <T> BaseResponse<T> ok(T data) {
        return new BaseResponse<>(ApplicationCode.SUCCESS.getCode(), ApplicationCode.SUCCESS.getDefaultMessage(), data);
    }

    public static BaseResponse<Void> ok() {
        return new BaseResponse<>(ApplicationCode.SUCCESS.getCode(), ApplicationCode.SUCCESS.getDefaultMessage(), null);
    }

    public static <T> BaseResponse<T> error(ApplicationCode appCode, String message) {
        return new BaseResponse<>(appCode.getCode(), message != null ? message : appCode.getDefaultMessage(), null);
    }
}
