package com.example.vivuviet.exception;

import lombok.Getter;

@Getter
public enum ApplicationCode {
    SUCCESS(0, "Thành công"),
    UNKNOWN_ERROR(1, "Lỗi hệ thống không xác định"),
    USER_DEACTIVATE(2, "Tài khoản đang bị khóa hoặc chưa kích hoạt"),
    USER_EXITS(3, "Dữ liệu đã tồn tại"),
    INPUT_INVALID(4, "Dữ liệu đầu vào không hợp lệ"),
    INVALID_PASSWORD(5, "Thông tin đăng nhập hoặc mật khẩu không đúng"),
    INVALID_TOKEN(6, "Phiên đăng nhập không hợp lệ hoặc đã hết hạn"),
    TOO_MANY_REQUESTS(7, "Quá nhiều yêu cầu, vui lòng thử lại sau");

    private final int code;
    private final String defaultMessage;

    ApplicationCode(int code, String defaultMessage) {
        this.code = code;
        this.defaultMessage = defaultMessage;
    }
}
