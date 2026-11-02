package com.example.vivuviet.unit.service;

import com.example.vivuviet.dto.request.auth.UpdateProfileRequest;
import com.example.vivuviet.dto.response.auth.ProfileResponse;
import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.exception.ApplicationException;
import com.example.vivuviet.repository.auth.UserRepository;
import com.example.vivuviet.service.auth.impl.ProfileServiceImpl;
import com.example.vivuviet.util.Enums.UserAccountStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProfileServiceImplTest {

    @Mock private UserRepository userRepository;
    @InjectMocks private ProfileServiceImpl profileService;

    private UserAccount user;

    @BeforeEach
    void setUp() {
        user = new UserAccount();
        user.setId(UUID.randomUUID());
        user.setFullName("Nguyen Van A");
        user.setPhone("0912345678");
        user.setEmail("a@test.vn");
        user.setAccountStatus(UserAccountStatus.ACTIVE);
        user.setPhoneVerifiedAt(OffsetDateTime.now(ZoneOffset.UTC));
    }

    @Test
    void getProfile_returnsMappedResponse() {
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
        ProfileResponse res = profileService.getProfile(user);
        assertThat(res.getFullName()).isEqualTo("Nguyen Van A");
        assertThat(res.getPhone()).isEqualTo("0912345678");
    }

    @Test
    void getProfile_missingUser_throwsNotFound() {
        when(userRepository.findById(user.getId())).thenReturn(Optional.empty());
        assertThatThrownBy(() -> profileService.getProfile(user))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("Không tìm thấy");
    }

    @Test
    void updateProfile_changesPhone_resetsPhoneVerifiedAt() {
        UpdateProfileRequest req = new UpdateProfileRequest();
        req.setFullName("  Tran Van B  ");
        req.setPhone("0987654321");

        when(userRepository.findByIdForUpdate(user.getId())).thenReturn(Optional.of(user));
        when(userRepository.existsByPhoneAndIdNot("0987654321", user.getId())).thenReturn(false);
        when(userRepository.saveAndFlush(any(UserAccount.class))).thenAnswer(inv -> inv.getArgument(0));

        ProfileResponse res = profileService.updateProfile(user, req);

        assertThat(res.getFullName()).isEqualTo("Tran Van B");
        assertThat(res.getPhone()).isEqualTo("0987654321");
        assertThat(res.getPhoneVerifiedAt()).isNull();
    }

    @Test
    void updateProfile_blankName_throwsBadRequest() {
        UpdateProfileRequest req = new UpdateProfileRequest();
        req.setFullName("   ");
        when(userRepository.findByIdForUpdate(user.getId())).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> profileService.updateProfile(user, req))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("Họ tên");
    }

    @Test
    void updateProfile_duplicatePhone_throwsConflict() {
        UpdateProfileRequest req = new UpdateProfileRequest();
        req.setPhone("0999888777");
        when(userRepository.findByIdForUpdate(user.getId())).thenReturn(Optional.of(user));
        when(userRepository.existsByPhoneAndIdNot("0999888777", user.getId())).thenReturn(true);

        assertThatThrownBy(() -> profileService.updateProfile(user, req))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("Số điện thoại đã được sử dụng");
    }

    @Test
    void updateProfile_BUG009_invalidNonBlankPhone_throwsBadRequestInsteadOfClearing() {
        UpdateProfileRequest req = new UpdateProfileRequest();
        req.setPhone("abc");
        when(userRepository.findByIdForUpdate(user.getId())).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> profileService.updateProfile(user, req))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("9 chữ số");
    }

    @Test
    void updateProfile_BUG009_invalidEmailFormat_throwsBadRequest() {
        UpdateProfileRequest req = new UpdateProfileRequest();
        req.setEmail("not-an-email");
        when(userRepository.findByIdForUpdate(user.getId())).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> profileService.updateProfile(user, req))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("định dạng");
    }

    @Test
    void updateProfile_clearingBothPhoneAndEmail_throwsBadRequest() {
        UpdateProfileRequest req = new UpdateProfileRequest();
        req.setPhone("");
        req.setEmail("");
        when(userRepository.findByIdForUpdate(user.getId())).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> profileService.updateProfile(user, req))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("ít nhất số điện thoại hoặc email");
    }
}
