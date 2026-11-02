package com.example.vivuviet.service.auth.impl;

import com.example.vivuviet.dto.request.auth.UpdateProfileRequest;
import com.example.vivuviet.dto.response.auth.ProfileResponse;
import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.exception.ApplicationCode;
import com.example.vivuviet.exception.ApplicationException;
import com.example.vivuviet.repository.auth.UserRepository;
import com.example.vivuviet.service.auth.ProfileService;
import com.example.vivuviet.util.NormalizationUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

@Service
@RequiredArgsConstructor
public class ProfileServiceImpl implements ProfileService {

    private final UserRepository userRepository;

    @Override
    @Transactional(readOnly = true)
    public ProfileResponse getProfile(UserAccount user) {
        UserAccount fresh = userRepository.findById(user.getId())
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy tài khoản"));
        return toResponse(fresh);
    }

    @Override
    @Transactional
    public ProfileResponse updateProfile(UserAccount user, UpdateProfileRequest request) {
        UserAccount entity = userRepository.findByIdForUpdate(user.getId())
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy tài khoản"));

        if (request.getFullName() != null) {
            String fullName = NormalizationUtils.trimToNull(request.getFullName());
            if (fullName == null) throw ApplicationException.badRequest("Họ tên không được để trống");
            entity.setFullName(fullName);
        }
        if (request.getPhone() != null) {
            String phone = NormalizationUtils.normalizePhone(request.getPhone());
            if (!request.getPhone().isBlank() && (phone == null || phone.length() < 9)) {
                throw ApplicationException.badRequest("Số điện thoại phải có ít nhất 9 chữ số");
            }
            if (phone != null && userRepository.existsByPhoneAndIdNot(phone, entity.getId())) {
                throw ApplicationException.conflict(ApplicationCode.USER_EXITS, "Số điện thoại đã được sử dụng");
            }
            if (!Objects.equals(phone, entity.getPhone())) {
                entity.setPhoneVerifiedAt(null);
            }
            entity.setPhone(phone);
        }
        if (request.getEmail() != null) {
            String email = NormalizationUtils.normalizeEmail(request.getEmail());
            if (email != null && !email.contains("@")) {
                throw ApplicationException.badRequest("Email không đúng định dạng");
            }
            if (email != null && userRepository.existsByEmailIgnoreCaseAndIdNot(email, entity.getId())) {
                throw ApplicationException.conflict(ApplicationCode.USER_EXITS, "Email đã được sử dụng");
            }
            entity.setEmail(email);
        }
        if (entity.getPhone() == null && entity.getEmail() == null) {
            throw ApplicationException.badRequest("Tài khoản phải có ít nhất số điện thoại hoặc email");
        }
        return toResponse(userRepository.saveAndFlush(entity));
    }

    private ProfileResponse toResponse(UserAccount u) {
        return ProfileResponse.builder()
                .id(u.getId())
                .fullName(u.getFullName())
                .email(u.getEmail())
                .phone(u.getPhone())
                .accountStatus(u.getAccountStatus())
                .phoneVerifiedAt(u.getPhoneVerifiedAt())
                .createdAt(u.getCreatedAt())
                .updatedAt(u.getUpdatedAt())
                .build();
    }
}
