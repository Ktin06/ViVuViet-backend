package com.example.vivuviet.service.auth;

import com.example.vivuviet.dto.request.auth.LoginRequest;
import com.example.vivuviet.dto.request.auth.RefreshRequest;
import com.example.vivuviet.dto.request.auth.RegisterRequest;
import com.example.vivuviet.dto.response.auth.MeResponse;
import com.example.vivuviet.dto.response.auth.MyCompanyResponse;
import com.example.vivuviet.dto.response.auth.TokenResponse;
import com.example.vivuviet.entity.auth.UserAccount;

import java.util.List;

public interface AuthService {

    MeResponse register(RegisterRequest request);

    TokenResponse login(LoginRequest request, String deviceInfo);

    TokenResponse login(LoginRequest request, String deviceInfo, String clientIp);

    TokenResponse refresh(RefreshRequest request, String deviceInfo);

    void logout(String refreshToken, String rawAccessToken);

    MeResponse getMe(UserAccount user);

    List<MyCompanyResponse> getMyCompanies(UserAccount user);
}
