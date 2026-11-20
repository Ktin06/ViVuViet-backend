package com.example.vivuviet.unit.service;

import com.example.vivuviet.dto.request.driver.CreateCompanyDriverRequest;
import com.example.vivuviet.dto.request.driver.ResetCompanyDriverPasswordRequest;
import com.example.vivuviet.dto.request.driver.UpdateCompanyDriverRequest;
import com.example.vivuviet.dto.request.driver.UpdateCompanyDriverStatusRequest;
import com.example.vivuviet.dto.response.PageResponse;
import com.example.vivuviet.dto.response.driver.CompanyDriverCredentialResponse;
import com.example.vivuviet.dto.response.driver.CompanyDriverResponse;
import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.entity.company.CompanyMember;
import com.example.vivuviet.entity.company.DriverProfile;
import com.example.vivuviet.exception.ApplicationException;
import com.example.vivuviet.repository.auth.AuthSessionRepository;
import com.example.vivuviet.repository.auth.UserRepository;
import com.example.vivuviet.repository.company.BusCompanyRepository;
import com.example.vivuviet.repository.company.CompanyMemberRepository;
import com.example.vivuviet.repository.company.CompanyMemberRoleRepository;
import com.example.vivuviet.repository.company.DriverProfileRepository;
import com.example.vivuviet.repository.trip.TripDriverAssignmentRepository;
import com.example.vivuviet.service.driver.CompanyDriverServiceImpl;
import com.example.vivuviet.util.Enums.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CompanyDriverServiceImplTest {

    @Mock private DriverProfileRepository driverProfileRepository;
    @Mock private BusCompanyRepository busCompanyRepository;
    @Mock private UserRepository userRepository;
    @Mock private CompanyMemberRepository companyMemberRepository;
    @Mock private CompanyMemberRoleRepository companyMemberRoleRepository;
    @Mock private TripDriverAssignmentRepository driverAssignmentRepository;
    @Mock private AuthSessionRepository authSessionRepository;
    @Mock private PasswordEncoder passwordEncoder;

    @InjectMocks private CompanyDriverServiceImpl companyDriverService;

    private UUID companyId;
    private BusCompany company;
    private UserAccount user;
    private CompanyMember membership;
    private DriverProfile profile;

    @BeforeEach
    void setUp() {
        companyId = UUID.randomUUID();
        company = new BusCompany();
        company.setId(companyId);
        company.setName("ViVu Express");

        user = new UserAccount();
        user.setId(UUID.randomUUID());
        user.setFullName("Tai Xe A");
        user.setPhone("0911000111");
        user.setEmail("txa@test.vn");
        user.setAccountStatus(UserAccountStatus.ACTIVE);

        membership = new CompanyMember();
        membership.setId(UUID.randomUUID());
        membership.setCompany(company);
        membership.setUser(user);
        membership.setStatus(CompanyMemberStatus.ACTIVE);

        profile = new DriverProfile();
        profile.setId(UUID.randomUUID());
        profile.setMembership(membership);
        profile.setEmployeeCode("TX-01");
        profile.setLicenseNumber("B2-12345");
        profile.setLicenseClass(LicenseClass.D2.name());
        profile.setLicenseExpiresOn(LocalDate.now().plusYears(2));
        profile.setStatus(DriverProfileStatus.ACTIVE);
    }

    @Test
    void createDriver_validRequest_createsAccountMembershipRoleAndReturnsTempPassword() {
        CreateCompanyDriverRequest req = new CreateCompanyDriverRequest();
        req.setFullName("  Nguyen Tai Xe  ");
        req.setPhone("0912345678");
        req.setEmail("driver@test.vn");
        req.setEmployeeCode("TX-09");
        req.setLicenseNumber("D-99999");
        req.setLicenseClass(LicenseClass.D2);
        req.setLicenseExpiresOn(LocalDate.now().plusYears(3));

        when(busCompanyRepository.findById(companyId)).thenReturn(Optional.of(company));
        when(userRepository.existsByPhone("0912345678")).thenReturn(false);
        when(userRepository.existsByEmailIgnoreCase("driver@test.vn")).thenReturn(false);
        when(driverProfileRepository.existsByLicenseNumberIgnoreCase("D-99999")).thenReturn(false);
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
        when(driverProfileRepository.saveAndFlush(any(DriverProfile.class))).thenAnswer(inv -> {
            DriverProfile p = inv.getArgument(0);
            p.setId(UUID.randomUUID());
            return p;
        });

        CompanyDriverCredentialResponse res = companyDriverService.createDriver(companyId, req);

        assertThat(res.getTemporaryPassword()).isNotBlank();
        assertThat(res.getDriver().getFullName()).isEqualTo("Nguyen Tai Xe");
        verify(companyMemberRoleRepository).saveAndFlush(any());
    }

    @Test
    void createDriver_duplicateLicenseNumber_throwsConflict() {
        CreateCompanyDriverRequest req = new CreateCompanyDriverRequest();
        req.setFullName("TX");
        req.setPhone("0912345678");
        req.setLicenseNumber("B2-12345");
        req.setLicenseClass(LicenseClass.D2);
        req.setLicenseExpiresOn(LocalDate.now().plusYears(1));

        when(busCompanyRepository.findById(companyId)).thenReturn(Optional.of(company));
        when(userRepository.existsByPhone("0912345678")).thenReturn(false);
        when(driverProfileRepository.existsByLicenseNumberIgnoreCase("B2-12345")).thenReturn(true);

        assertThatThrownBy(() -> companyDriverService.createDriver(companyId, req))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("giấy phép lái xe");
    }

    @Test
    void updateDriverStatus_locked_suspendsProfile() {
        UpdateCompanyDriverStatusRequest req = new UpdateCompanyDriverStatusRequest();
        req.setStatus(CompanyDriverStatus.LOCKED);
        req.setNote("Tam dinh chi");

        when(driverProfileRepository.findByCompanyIdAndUserId(companyId, user.getId())).thenReturn(Optional.of(profile));
        when(driverProfileRepository.saveAndFlush(any())).thenReturn(profile);

        CompanyDriverResponse res = companyDriverService.updateDriverStatus(companyId, user.getId(), req);

        assertThat(res.getStatus()).isEqualTo(CompanyDriverStatus.LOCKED);
        assertThat(profile.getStatus()).isEqualTo(DriverProfileStatus.SUSPENDED);
        assertThat(res.getStatusNote()).isEqualTo("Tam dinh chi");
    }

    @Test
    void updateDriver_updatesFieldsSuccessfully() {
        UpdateCompanyDriverRequest req = new UpdateCompanyDriverRequest();
        req.setFullName("Tai Xe Moi");
        when(driverProfileRepository.findByCompanyIdAndUserId(companyId, user.getId())).thenReturn(Optional.of(profile));
        when(driverProfileRepository.saveAndFlush(any())).thenReturn(profile);

        CompanyDriverResponse res = companyDriverService.updateDriver(companyId, user.getId(), req);
        assertThat(res.getFullName()).isEqualTo("Tai Xe Moi");
    }

    @Test
    void resetPassword_encodesNewPasswordAndRevokesSessions() {
        ResetCompanyDriverPasswordRequest req = new ResetCompanyDriverPasswordRequest();
        req.setNote("Quen mat khau");
        when(driverProfileRepository.findByCompanyIdAndUserId(companyId, user.getId())).thenReturn(Optional.of(profile));
        when(passwordEncoder.encode(anyString())).thenReturn("new-hash");

        CompanyDriverCredentialResponse res = companyDriverService.resetPassword(companyId, user.getId(), req);

        assertThat(res.getTemporaryPassword()).isNotBlank();
        verify(authSessionRepository).revokeAllByUserId(eq(user.getId()), any());
    }

    @Test
    void listDrivers_returnsPagedDriversWithTripCounts() {
        when(driverProfileRepository.searchByCompany(eq(companyId), eq(DriverProfileStatus.ACTIVE), eq("%tx%"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(profile)));
        when(driverAssignmentRepository.countRecentTripsByProfiles(any(), any())).thenReturn(List.of());

        PageResponse<CompanyDriverResponse> page = companyDriverService.listDrivers(companyId, "TX", CompanyDriverStatus.ACTIVE, 0, 10);
        assertThat(page.getContent()).hasSize(1);
        assertThat(page.getContent().get(0).getEmployeeCode()).isEqualTo("TX-01");
    }
}
