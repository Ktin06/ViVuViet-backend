package com.example.vivuviet.unit;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.example.vivuviet.dto.response.BaseResponse;
import com.example.vivuviet.exception.ApplicationCode;
import com.example.vivuviet.exception.ApplicationException;
import com.example.vivuviet.exception.GlobalExceptionHandler;
import com.example.vivuviet.security.RequestCorrelationFilter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void handleApplicationException_returnsExactStatusAndErrorCode() {
        ApplicationException ex = new ApplicationException(
                ApplicationCode.INPUT_INVALID, HttpStatus.BAD_REQUEST, "Số ghế không hợp lệ"
        );

        ResponseEntity<BaseResponse<Void>> res = handler.handleApplicationException(ex);

        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(res.getBody()).isNotNull();
        assertThat(res.getBody().getMessage()).isEqualTo("Số ghế không hợp lệ");
    }

    @Test
    void handleApplicationException_tooManyRequests_returns429WithRetryAfter() {
        ApplicationException ex = ApplicationException.tooManyRequests("Đăng nhập sai quá nhiều lần");

        ResponseEntity<BaseResponse<Void>> res = handler.handleApplicationException(ex);

        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(res.getHeaders().getFirst("Retry-After")).isEqualTo("900");
        assertThat(res.getBody()).isNotNull();
        assertThat(res.getBody().getCode()).isEqualTo(ApplicationCode.TOO_MANY_REQUESTS.getCode());
        assertThat(res.getBody().getMessage()).contains("Đăng nhập sai quá nhiều lần");
    }

    @Test
    void handleApplicationException_non429_hasNoRetryAfterHeader() {
        ApplicationException ex = ApplicationException.badRequest("Sai dữ liệu");

        ResponseEntity<BaseResponse<Void>> res = handler.handleApplicationException(ex);

        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(res.getHeaders().getFirst("Retry-After")).isNull();
    }

    @Test
    void handleDataIntegrity_detectsActiveSeatUniqueConstraintViolation() {
        DataIntegrityViolationException ex = new DataIntegrityViolationException(
                "duplicate key value violates unique constraint \"uk_tickets_active_seat\""
        );

        ResponseEntity<BaseResponse<Void>> res = handler.handleDataIntegrity(ex);

        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(res.getBody()).isNotNull();
        assertThat(res.getBody().getMessage()).contains("ghế đã có người giữ hoặc đặt");
    }

    @Test
    void handleDataIntegrity_unknownConstraint_returns409GenericWithoutSeatOrLeak() {
        DataIntegrityViolationException ex = new DataIntegrityViolationException(
                "insert or update on table \"tickets\" violates foreign key constraint \"fk_unknown_col\"");

        ResponseEntity<BaseResponse<Void>> res = handler.handleDataIntegrity(ex);

        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(res.getBody()).isNotNull();
        assertThat(res.getBody().getCode()).isEqualTo(ApplicationCode.UNKNOWN_ERROR.getCode());
        assertThat(res.getBody().getCode()).isNotEqualTo(ApplicationCode.USER_EXITS.getCode());
        assertThat(res.getBody().getMessage()).isEqualTo("Dữ liệu không hợp lệ");
        assertThat(res.getBody().getMessage()).doesNotContainIgnoringCase("ghế");
        assertThat(res.getBody().getMessage()).doesNotContain("tickets", "fk_unknown_col", "contact_phone");
    }

    @Test
    void handleDataIntegrity_contactPhoneCheckConstraint_returns400InvalidInput() {
        DataIntegrityViolationException ex = new DataIntegrityViolationException(
                "new row for relation \"bookings\" violates check constraint \"ck_bookings_contact_phone_format\"");

        ResponseEntity<BaseResponse<Void>> res = handler.handleDataIntegrity(ex);

        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(res.getBody()).isNotNull();
        assertThat(res.getBody().getCode()).isEqualTo(ApplicationCode.INPUT_INVALID.getCode());
        assertThat(res.getBody().getMessage()).isEqualTo("Số điện thoại không hợp lệ");
        assertThat(res.getBody().getMessage()).doesNotContainIgnoringCase("ghế");
        assertThat(res.getBody().getMessage()).doesNotContain("bookings", "ck_bookings_contact_phone_format");
    }

    @Test
    void handleDataIntegrity_usersPhoneUniqueConstraint_returns400InvalidPhone() {
        DataIntegrityViolationException ex = new DataIntegrityViolationException(
                "duplicate key value violates unique constraint \"uk_users_phone\"");

        ResponseEntity<BaseResponse<Void>> res = handler.handleDataIntegrity(ex);

        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(res.getBody()).isNotNull();
        assertThat(res.getBody().getCode()).isEqualTo(ApplicationCode.INPUT_INVALID.getCode());
        assertThat(res.getBody().getMessage()).isEqualTo("Số điện thoại không hợp lệ");
        assertThat(res.getBody().getMessage()).doesNotContain("uk_users_phone");
    }

    @Test
    void handleAccessDenied_returns403Forbidden() {
        ResponseEntity<BaseResponse<Void>> res = handler.handleAccessDenied(new AccessDeniedException("Denied"));

        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(res.getBody()).isNotNull();
        assertThat(res.getBody().getMessage()).contains("không có quyền");
    }

    @Test
    void handleBadInput_missingServletRequestParam_returns400BadRequest() {
        ResponseEntity<BaseResponse<Void>> res = handler.handleBadInput(
                new MissingServletRequestParameterException("departureDate", "LocalDate"));

        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(res.getBody()).isNotNull();
        assertThat(res.getBody().getCode()).isEqualTo(ApplicationCode.INPUT_INVALID.getCode());
    }

    @Test
    void handleNotFound_noResourceFound_returns404NotFound() {
        ResponseEntity<BaseResponse<Void>> res = handler.handleNotFound(
                new NoResourceFoundException(HttpMethod.GET, "unknown/path", "unknown/path"));

        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void handleMethodNotAllowed_returns405MethodNotAllowed() {
        ResponseEntity<BaseResponse<Void>> res = handler.handleMethodNotAllowed(
                new HttpRequestMethodNotSupportedException("DELETE"));

        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
    }

    @Test
    void handleUnhandled_returns500WithGenericMessage() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/dat-cho");

        ResponseEntity<BaseResponse<Void>> res = handler.handleUnhandled(
                new RuntimeException("boom"), request);

        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(res.getBody()).isNotNull();
        assertThat(res.getBody().getCode()).isEqualTo(ApplicationCode.UNKNOWN_ERROR.getCode());
        assertThat(res.getBody().getMessage()).isEqualTo("Đã xảy ra lỗi hệ thống");
    }

    @Test
    void handleUnhandled_logsErrorWithCorrelationIdAndNoSensitiveData() {
        Logger logger = (Logger) LoggerFactory.getLogger(GlobalExceptionHandler.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        MDC.put(RequestCorrelationFilter.MDC_KEY, "req-test-123");
        try {
            RuntimeException ex = new RuntimeException(
                    "password=supersecret123 Authorization=Bearer abc.def.ghi contactPhone=0912345678");
            MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/dat-cho");

            ResponseEntity<BaseResponse<Void>> res = handler.handleUnhandled(ex, request);

            assertThat(res.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
            List<ILoggingEvent> errorEvents = appender.list.stream()
                    .filter(event -> event.getLevel() == Level.ERROR)
                    .toList();
            assertThat(errorEvents).hasSize(1);
            String formatted = errorEvents.get(0).getFormattedMessage();
            assertThat(formatted).contains("requestId=req-test-123");
            assertThat(formatted).contains("method=POST");
            assertThat(formatted).contains("path=/api/v1/dat-cho");
            assertThat(formatted).contains("type=java.lang.RuntimeException");
            assertThat(formatted).doesNotContain("supersecret123", "Bearer abc.def.ghi", "0912345678");
        } finally {
            MDC.remove(RequestCorrelationFilter.MDC_KEY);
            logger.detachAppender(appender);
        }
    }

    @Test
    void handleUnhandled_sanitizeMasksSensitivePairs() {
        assertThat(GlobalExceptionHandler.sanitize("login failed for user with password=abc123"))
                .isEqualTo("login failed for user with password=***");
        assertThat(GlobalExceptionHandler.sanitize("token: xyz789 expired"))
                .isEqualTo("token=*** expired");
        assertThat(GlobalExceptionHandler.sanitize("no sensitive data here"))
                .isEqualTo("no sensitive data here");
        assertThat(GlobalExceptionHandler.sanitize(null)).isEmpty();
        assertThat(GlobalExceptionHandler.sanitize("   ")).isEmpty();
    }

    @Test
    void handleUnhandled_clientError4xx_mapsStatusAndDoesNotLogAtErrorLevel() {
        Logger logger = (Logger) LoggerFactory.getLogger(GlobalExceptionHandler.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/khong-ton-tai");

            ResponseEntity<BaseResponse<Void>> res = handler.handleUnhandled(
                    new ResponseStatusException(HttpStatus.BAD_REQUEST, "bad input"), request);

            assertThat(res.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(res.getBody()).isNotNull();
            assertThat(res.getBody().getCode()).isEqualTo(ApplicationCode.INPUT_INVALID.getCode());
            assertThat(appender.list).noneMatch(event -> event.getLevel() == Level.ERROR);
        } finally {
            logger.detachAppender(appender);
        }
    }
}
