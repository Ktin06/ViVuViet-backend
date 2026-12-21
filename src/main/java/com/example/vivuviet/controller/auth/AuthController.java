package com.example.vivuviet.controller.auth;

import com.example.vivuviet.dto.request.BaseRequest;
import com.example.vivuviet.dto.request.auth.LoginRequest;
import com.example.vivuviet.dto.request.auth.RefreshRequest;
import com.example.vivuviet.dto.request.auth.RegisterRequest;
import com.example.vivuviet.dto.response.BaseResponse;
import com.example.vivuviet.dto.response.auth.MeResponse;
import com.example.vivuviet.dto.response.auth.TokenResponse;
import com.example.vivuviet.service.auth.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    public BaseResponse<MeResponse> register(@Valid @RequestBody BaseRequest<RegisterRequest> request) {
        return BaseResponse.ok(authService.register(request.getWsRequest()));
    }

    @PostMapping("/login")
    public BaseResponse<TokenResponse> login(
            @Valid @RequestBody BaseRequest<LoginRequest> request,
            HttpServletRequest httpRequest
    ) {
        return BaseResponse.ok(authService.login(
                request.getWsRequest(), httpRequest.getHeader(HttpHeaders.USER_AGENT), resolveClientIp(httpRequest)));
    }

    private String resolveClientIp(HttpServletRequest httpRequest) {
        String forwarded = httpRequest.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            String first = forwarded.split(",")[0].trim();
            if (!first.isEmpty()) {
                return first;
            }
        }
        return httpRequest.getRemoteAddr();
    }

    @PostMapping("/refresh")
    public BaseResponse<TokenResponse> refresh(
            @Valid @RequestBody BaseRequest<RefreshRequest> request,
            HttpServletRequest httpRequest
    ) {
        return BaseResponse.ok(authService.refresh(request.getWsRequest(), httpRequest.getHeader(HttpHeaders.USER_AGENT)));
    }

    @PostMapping("/logout")
    public BaseResponse<Void> logout(
            @RequestBody(required = false) BaseRequest<RefreshRequest> request,
            Authentication authentication
    ) {
        String refreshToken = (request != null && request.getWsRequest() != null)
                ? request.getWsRequest().getRefreshToken()
                : null;
        String rawAccess = (authentication != null && authentication.getCredentials() instanceof String s) ? s : null;
        authService.logout(refreshToken, rawAccess);
        return BaseResponse.ok();
    }
}
