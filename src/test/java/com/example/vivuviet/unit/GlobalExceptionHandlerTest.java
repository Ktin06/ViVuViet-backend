package com.example.vivuviet.unit;

import com.example.vivuviet.dto.response.BaseResponse;
import com.example.vivuviet.exception.ApplicationCode;
import com.example.vivuviet.exception.ApplicationException;
import com.example.vivuviet.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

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
}
