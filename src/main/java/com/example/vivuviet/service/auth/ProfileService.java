package com.example.vivuviet.service.auth;

import com.example.vivuviet.dto.request.auth.UpdateProfileRequest;
import com.example.vivuviet.dto.response.auth.ProfileResponse;
import com.example.vivuviet.entity.auth.UserAccount;

public interface ProfileService {

    ProfileResponse getProfile(UserAccount user);

    ProfileResponse updateProfile(UserAccount user, UpdateProfileRequest request);
}
