package com.example.vivuviet.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class ApplicationException extends RuntimeException {

    private final ApplicationCode applicationCode;
    private final HttpStatus httpStatus;

    public ApplicationException(ApplicationCode applicationCode, HttpStatus httpStatus, String message) {
        super(message != null ? message : applicationCode.getDefaultMessage());
        this.applicationCode = applicationCode;
        this.httpStatus = httpStatus;
    }

    public static ApplicationException badRequest(String message) {
        return new ApplicationException(ApplicationCode.INPUT_INVALID, HttpStatus.BAD_REQUEST, message);
    }

    public static ApplicationException notFound(String message) {
        return new ApplicationException(ApplicationCode.UNKNOWN_ERROR, HttpStatus.NOT_FOUND, message);
    }

    public static ApplicationException conflict(ApplicationCode code, String message) {
        return new ApplicationException(code, HttpStatus.CONFLICT, message);
    }

    public static ApplicationException conflict(String message) {
        return new ApplicationException(ApplicationCode.UNKNOWN_ERROR, HttpStatus.CONFLICT, message);
    }

    public static ApplicationException unauthorized(ApplicationCode code, String message) {
        return new ApplicationException(code, HttpStatus.UNAUTHORIZED, message);
    }

    public static ApplicationException forbidden(String message) {
        return new ApplicationException(ApplicationCode.UNKNOWN_ERROR, HttpStatus.FORBIDDEN, message);
    }

    public static ApplicationException tooManyRequests(String message) {
        return new ApplicationException(ApplicationCode.TOO_MANY_REQUESTS, HttpStatus.TOO_MANY_REQUESTS, message);
    }
}
