package com.example.vivuviet.exception;

import com.example.vivuviet.dto.response.BaseResponse;
import com.example.vivuviet.security.RequestCorrelationFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingPathVariableException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.regex.Pattern;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final Pattern SENSITIVE_PAIR = Pattern.compile(
            "(?i)(password|passwd|secret|token|authorization|bearer|phone|contactphone|email)\\s*[=:]\\s*[^,;\\s]+");

    private static final String DEFAULT_RETRY_AFTER_SECONDS = "900";

    @ExceptionHandler(ApplicationException.class)
    public ResponseEntity<BaseResponse<Void>> handleApplicationException(ApplicationException ex) {
        ResponseEntity.BodyBuilder builder = ResponseEntity.status(ex.getHttpStatus());
        if (ex.getHttpStatus() == HttpStatus.TOO_MANY_REQUESTS) {
            builder.header(HttpHeaders.RETRY_AFTER, DEFAULT_RETRY_AFTER_SECONDS);
        }
        return builder.body(BaseResponse.error(ex.getApplicationCode(), ex.getMessage()));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<BaseResponse<Void>> handleResponseStatusException(ResponseStatusException ex) {
        HttpStatus status = HttpStatus.resolve(ex.getStatusCode().value());
        ApplicationCode code = (status == HttpStatus.BAD_REQUEST)
                ? ApplicationCode.INPUT_INVALID
                : (status == HttpStatus.UNAUTHORIZED ? ApplicationCode.INVALID_TOKEN : ApplicationCode.UNKNOWN_ERROR);
        String msg = ex.getReason() != null ? ex.getReason() : ex.getMessage();
        return ResponseEntity.status(ex.getStatusCode()).body(BaseResponse.error(code, msg));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<BaseResponse<Void>> handleValidation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining("; "));
        if (message.isBlank()) {
            message = ApplicationCode.INPUT_INVALID.getDefaultMessage();
        }
        return ResponseEntity.badRequest().body(BaseResponse.error(ApplicationCode.INPUT_INVALID, message));
    }

    @ExceptionHandler({
            ConstraintViolationException.class,
            MissingServletRequestParameterException.class,
            MissingPathVariableException.class,
            ServletRequestBindingException.class,
            MethodArgumentTypeMismatchException.class,
            HttpMessageNotReadableException.class,
            HandlerMethodValidationException.class,
            BindException.class
    })
    public ResponseEntity<BaseResponse<Void>> handleBadInput(Exception ex) {
        return ResponseEntity.badRequest()
                .body(BaseResponse.error(ApplicationCode.INPUT_INVALID, "Dữ liệu yêu cầu không hợp lệ"));
    }

    @ExceptionHandler({NoResourceFoundException.class, NoHandlerFoundException.class})
    public ResponseEntity<BaseResponse<Void>> handleNotFound(Exception ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(BaseResponse.error(ApplicationCode.UNKNOWN_ERROR, "Không tìm thấy đường dẫn API yêu cầu"));
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<BaseResponse<Void>> handleMethodNotAllowed(HttpRequestMethodNotSupportedException ex) {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                .body(BaseResponse.error(ApplicationCode.UNKNOWN_ERROR, "Phương thức HTTP không được hỗ trợ"));
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<BaseResponse<Void>> handleUnsupportedMediaType(HttpMediaTypeNotSupportedException ex) {
        return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
                .body(BaseResponse.error(ApplicationCode.INPUT_INVALID, "Định dạng Content-Type không được hỗ trợ"));
    }

    @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
    public ResponseEntity<BaseResponse<Void>> handleNotAcceptable(HttpMediaTypeNotAcceptableException ex) {
        return ResponseEntity.status(HttpStatus.NOT_ACCEPTABLE)
                .body(BaseResponse.error(ApplicationCode.INPUT_INVALID, "Định dạng phản hồi không được hỗ trợ"));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<BaseResponse<Void>> handleDataIntegrity(DataIntegrityViolationException ex) {
        String msg = ex.getMostSpecificCause() != null && ex.getMostSpecificCause().getMessage() != null
                ? ex.getMostSpecificCause().getMessage()
                : "";
        if (msg.contains("uk_tickets_active_seat")) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(BaseResponse.error(ApplicationCode.UNKNOWN_ERROR, "Một hoặc nhiều ghế đã có người giữ hoặc đặt"));
        }
        if (msg.contains("contact_phone") || msg.contains("passenger_phone")
                || msg.contains("uk_users_phone") || msg.contains("ck_users_phone")) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(BaseResponse.error(ApplicationCode.INPUT_INVALID, "Số điện thoại không hợp lệ"));
        }
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(BaseResponse.error(ApplicationCode.UNKNOWN_ERROR, "Dữ liệu không hợp lệ"));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<BaseResponse<Void>> handleAccessDenied(AccessDeniedException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(BaseResponse.error(ApplicationCode.UNKNOWN_ERROR, "Bạn không có quyền thực hiện thao tác này"));
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<BaseResponse<Void>> handleAuthentication(AuthenticationException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(BaseResponse.error(ApplicationCode.INVALID_TOKEN, "Chưa đăng nhập hoặc phiên đã hết hạn"));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<BaseResponse<Void>> handleUnhandled(Exception ex, HttpServletRequest request) {
        if (ex instanceof ErrorResponse err && err.getStatusCode().is4xxClientError()) {
            ApplicationCode code = err.getStatusCode().value() == 400
                    ? ApplicationCode.INPUT_INVALID
                    : ApplicationCode.UNKNOWN_ERROR;
            log.debug("Client error status={} requestId={} method={} path={} type={}",
                    err.getStatusCode().value(), MDC.get(RequestCorrelationFilter.MDC_KEY),
                    request.getMethod(), request.getRequestURI(), ex.getClass().getName());
            return ResponseEntity.status(err.getStatusCode())
                    .body(BaseResponse.error(code, "Yêu cầu không hợp lệ"));
        }
        log.error("Unhandled error requestId={} method={} path={} type={} msg={}",
                MDC.get(RequestCorrelationFilter.MDC_KEY),
                request.getMethod(), request.getRequestURI(),
                ex.getClass().getName(), sanitize(ex.getMessage()));
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(BaseResponse.error(ApplicationCode.UNKNOWN_ERROR, "Đã xảy ra lỗi hệ thống"));
    }

    public static String sanitize(String message) {
        if (message == null || message.isBlank()) {
            return "";
        }
        return SENSITIVE_PAIR.matcher(message).replaceAll("$1=***");
    }
}
