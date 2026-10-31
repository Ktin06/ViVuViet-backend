package com.example.vivuviet.controller.auth;

import com.example.vivuviet.dto.request.BaseRequest;
import com.example.vivuviet.dto.request.auth.UpdateProfileRequest;
import com.example.vivuviet.dto.response.BaseResponse;
import com.example.vivuviet.dto.response.auth.MeResponse;
import com.example.vivuviet.dto.response.auth.MyCompanyResponse;
import com.example.vivuviet.dto.response.auth.ProfileResponse;
import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.security.CompanyAuthorization;
import com.example.vivuviet.service.auth.AuthService;
import com.example.vivuviet.service.auth.ProfileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/me")
@RequiredArgsConstructor
public class MeController {

    private final AuthService authService;
    private final ProfileService profileService;

    @GetMapping
    public BaseResponse<MeResponse> getMe(Authentication authentication) {
        UserAccount user = CompanyAuthorization.requireUser(authentication);
        return BaseResponse.ok(authService.getMe(user));
    }

    @GetMapping("/companies")
    public BaseResponse<List<MyCompanyResponse>> getMyCompanies(Authentication authentication) {
        UserAccount user = CompanyAuthorization.requireUser(authentication);
        return BaseResponse.ok(authService.getMyCompanies(user));
    }

    @GetMapping("/profile")
    public BaseResponse<ProfileResponse> getProfile(Authentication authentication) {
        UserAccount user = CompanyAuthorization.requireUser(authentication);
        return BaseResponse.ok(profileService.getProfile(user));
    }

    @PatchMapping("/profile")
    public BaseResponse<ProfileResponse> updateProfile(
            Authentication authentication,
            @Valid @RequestBody BaseRequest<UpdateProfileRequest> request
    ) {
        UserAccount user = CompanyAuthorization.requireUser(authentication);
        return BaseResponse.ok(profileService.updateProfile(user, request.getWsRequest()));
    }
}
