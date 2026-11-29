package com.example.vivuviet.unit.service;

import com.example.vivuviet.dto.request.admin.CreateCompanyAdminRequest;
import com.example.vivuviet.dto.request.admin.ResetCompanyAdminPasswordRequest;
import com.example.vivuviet.dto.request.admin.UpdateCompanyAdminStatusRequest;
import com.example.vivuviet.dto.response.admin.CompanyAdminCredentialResponse;
import com.example.vivuviet.dto.response.admin.CompanyAdminListResponse;
import com.example.vivuviet.dto.response.admin.CompanyAdminResponse;
import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.entity.company.CompanyMember;
import com.example.vivuviet.exception.ApplicationException;
import com.example.vivuviet.repository.auth.AuthSessionRepository;
import com.example.vivuviet.repository.auth.UserRepository;
import com.example.vivuviet.repository.company.BusCompanyRepository;
import com.example.vivuviet.repository.company.CompanyMemberRepository;
import com.example.vivuviet.repository.company.CompanyMemberRoleRepository;
import com.example.vivuviet.service.admin.CompanyAdminServiceImpl;
import com.example.vivuviet.util.Enums.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CompanyAdminServiceImplTest {

    @Mock private CompanyMemberRepository companyMemberRepository;
    @Mock private CompanyMemberRoleRepository companyMemberRoleRepository;
    @Mock private BusCompanyRepository busCompanyRepository;
    @Mock private UserRepository userRepository;
    @Mock private AuthSessionRepository authSessionRepository;
    @Mock private PasswordEncoder passwordEncoder;

    @InjectMocks private CompanyAdminServiceImpl adminService;

    private UUID companyId;
    private BusCompany company;
    private UserAccount actor;
    private CompanyMember targetMember;

    @BeforeEach
    void setUp() {
        companyId = UUID.randomUUID();
        company = new BusCompany();
        company.setId(companyId);

        actor = new UserAccount();
        actor.setId(UUID.randomUUID());
        actor.setFullName("Actor Admin");

        UserAccount targetUser = new UserAccount();
        targetUser.setId(UUID.randomUUID());
        targetUser.setFullName("Target Admin");
        targetUser.setPhone("0912000111");
        targetUser.setAccountStatus(UserAccountStatus.ACTIVE);

        targetMember = new CompanyMember();
        targetMember.setId(UUID.randomUUID());
        targetMember.setCompany(company);
        targetMember.setUser(targetUser);
        targetMember.setStatus(CompanyMemberStatus.ACTIVE);
    }

    @Test
    void createAdmin_validRequest_returnsTemporaryPassword() {
        CreateCompanyAdminRequest req = new CreateCompanyAdminRequest();
        req.setFullName("Admin Moi");
        req.setPhone("0988777666");
        req.setEmail("adminnew@test.vn");

        when(busCompanyRepository.findById(companyId)).thenReturn(Optional.of(company));
        when(userRepository.existsByPhone("0988777666")).thenReturn(false);
        when(userRepository.existsByEmailIgnoreCase("adminnew@test.vn")).thenReturn(false);
        when(passwordEncoder.encode(anyString())).thenReturn("hashed");
        when(userRepository.saveAndFlush(any(UserAccount.class))).thenAnswer(inv -> {
            UserAccount u = inv.getArgument(0);
            u.setId(UUID.randomUUID());
            return u;
        });
        when(companyMemberRepository.saveAndFlush(any(CompanyMember.class))).thenAnswer(inv -> {
            CompanyMember m = inv.getArgument(0);
            m.setId(UUID.randomUUID());
            return m;
        });

        CompanyAdminCredentialResponse res = adminService.createAdmin(companyId, req);

        assertThat(res.getTemporaryPassword()).isNotBlank();
        assertThat(res.getAdmin().getFullName()).isEqualTo("Admin Moi");
        verify(companyMemberRoleRepository).saveAndFlush(any());
    }

    @Test
    void updateAdminStatus_selfSuspend_throwsBadRequest() {
        UpdateCompanyAdminStatusRequest req = new UpdateCompanyAdminStatusRequest();
        req.setStatus(CompanyMemberStatus.SUSPENDED);
        when(companyMemberRepository.findCompanyAdminByUserId(companyId, actor.getId())).thenReturn(Optional.of(targetMember));

        assertThatThrownBy(() -> adminService.updateAdminStatus(companyId, actor.getId(), req, actor))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("chính mình");
    }

    @Test
    void updateAdminStatus_lastActiveAdmin_throwsConflict() {
        UpdateCompanyAdminStatusRequest req = new UpdateCompanyAdminStatusRequest();
        req.setStatus(CompanyMemberStatus.SUSPENDED);
        when(companyMemberRepository.findCompanyAdminByUserId(companyId, targetMember.getUser().getId()))
                .thenReturn(Optional.of(targetMember));
        when(companyMemberRepository.countActiveAdmins(companyId)).thenReturn(1L);

        assertThatThrownBy(() -> adminService.updateAdminStatus(companyId, targetMember.getUser().getId(), req, actor))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("ít nhất 1 quản trị viên");
    }

    @Test
    void updateAdminStatus_withMultipleAdmins_suspendsAndRevokesSessions() {
        UpdateCompanyAdminStatusRequest req = new UpdateCompanyAdminStatusRequest();
        req.setStatus(CompanyMemberStatus.SUSPENDED);
        when(companyMemberRepository.findCompanyAdminByUserId(companyId, targetMember.getUser().getId()))
                .thenReturn(Optional.of(targetMember));
        when(companyMemberRepository.countActiveAdmins(companyId)).thenReturn(2L);
        when(companyMemberRepository.saveAndFlush(any())).thenReturn(targetMember);

        CompanyAdminResponse res = adminService.updateAdminStatus(companyId, targetMember.getUser().getId(), req, actor);
        assertThat(res.getStatus()).isEqualTo(CompanyMemberStatus.SUSPENDED);
        verify(authSessionRepository).revokeAllByUserId(eq(targetMember.getUser().getId()), any());
    }

    @Test
    void resetPassword_revokesSessionsAndReturnsNewPassword() {
        when(companyMemberRepository.findCompanyAdminByUserId(companyId, targetMember.getUser().getId()))
                .thenReturn(Optional.of(targetMember));
        when(passwordEncoder.encode(anyString())).thenReturn("new-hash");

        CompanyAdminCredentialResponse res = adminService.resetPassword(
                companyId, targetMember.getUser().getId(), new ResetCompanyAdminPasswordRequest());

        assertThat(res.getTemporaryPassword()).isNotBlank();
        verify(authSessionRepository).revokeAllByUserId(eq(targetMember.getUser().getId()), any());
    }

    @Test
    void listAdmins_paginatesAndCountsSummary() {
        when(companyMemberRepository.findCompanyAdmins(companyId, null, null)).thenReturn(List.of(targetMember));
        CompanyAdminListResponse res = adminService.listAdmins(companyId, null, null, 0, 10);
        assertThat(res.getSummary().getTotal()).isEqualTo(1L);
        assertThat(res.getPage().getContent()).hasSize(1);
    }
}
