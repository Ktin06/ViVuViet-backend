package com.example.vivuviet.service.driver;

import com.example.vivuviet.dto.request.driver.CreateCompanyDriverRequest;
import com.example.vivuviet.dto.request.driver.ResetCompanyDriverPasswordRequest;
import com.example.vivuviet.dto.request.driver.UpdateCompanyDriverRequest;
import com.example.vivuviet.dto.request.driver.UpdateCompanyDriverStatusRequest;
import com.example.vivuviet.dto.response.PageResponse;
import com.example.vivuviet.dto.response.driver.CompanyDriverCredentialResponse;
import com.example.vivuviet.dto.response.driver.CompanyDriverDetailResponse;
import com.example.vivuviet.dto.response.driver.CompanyDriverResponse;
import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.entity.company.CompanyMember;
import com.example.vivuviet.entity.company.CompanyMemberRole;
import com.example.vivuviet.entity.company.DriverProfile;
import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.entity.trip.TripDriverAssignment;
import com.example.vivuviet.exception.ApplicationException;
import com.example.vivuviet.repository.auth.AuthSessionRepository;
import com.example.vivuviet.repository.auth.UserRepository;
import com.example.vivuviet.repository.company.BusCompanyRepository;
import com.example.vivuviet.repository.company.CompanyMemberRepository;
import com.example.vivuviet.repository.company.CompanyMemberRoleRepository;
import com.example.vivuviet.repository.company.DriverProfileRepository;
import com.example.vivuviet.repository.trip.TripDriverAssignmentRepository;
import com.example.vivuviet.util.Enums.*;
import com.example.vivuviet.util.NormalizationUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CompanyDriverServiceImpl implements CompanyDriverService {

    private static final String TEMP_PWD_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789@#!";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final DriverProfileRepository driverProfileRepository;
    private final BusCompanyRepository busCompanyRepository;
    private final UserRepository userRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final CompanyMemberRoleRepository companyMemberRoleRepository;
    private final TripDriverAssignmentRepository driverAssignmentRepository;
    private final AuthSessionRepository authSessionRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CompanyDriverResponse> listDrivers(
            UUID companyId, String search, CompanyDriverStatus status, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        DriverProfileStatus profileStatus = toProfileStatus(status);
        String pattern = NormalizationUtils.toLikePattern(search);

        Page<DriverProfile> driverPage = driverProfileRepository.searchByCompany(
                companyId, profileStatus, pattern, PageRequest.of(safePage, safeSize));

        List<DriverProfile> profiles = driverPage.getContent();
        Map<UUID, Long> tripCountMap = new HashMap<>();
        if (!profiles.isEmpty()) {
            List<UUID> profileIds = profiles.stream().map(DriverProfile::getId).toList();
            OffsetDateTime since = OffsetDateTime.now(ZoneOffset.UTC).minusDays(30);
            for (TripDriverAssignmentRepository.DriverTripCountProjection row :
                    driverAssignmentRepository.countRecentTripsByProfiles(profileIds, since)) {
                tripCountMap.put(row.getDriverProfileId(), row.getTripCount());
            }
        }

        List<CompanyDriverResponse> items = profiles.stream()
                .map(dp -> toDriverResponse(dp, tripCountMap.getOrDefault(dp.getId(), 0L)))
                .toList();

        return PageResponse.<CompanyDriverResponse>builder()
                .content(items)
                .page(safePage)
                .size(safeSize)
                .totalElements(driverPage.getTotalElements())
                .totalPages(driverPage.getTotalPages())
                .first(driverPage.isFirst())
                .last(driverPage.isLast())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyDriverDetailResponse getDriverDetail(UUID companyId, UUID driverUserId) {
        DriverProfile profile = driverProfileRepository.findByCompanyIdAndUserId(companyId, driverUserId)
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy tài xế"));

        OffsetDateTime since = OffsetDateTime.now(ZoneOffset.UTC).minusDays(30);
        long tripCount30 = driverAssignmentRepository.countRecentTripsByProfiles(List.of(profile.getId()), since)
                .stream().mapToLong(TripDriverAssignmentRepository.DriverTripCountProjection::getTripCount).sum();

        List<TripDriverAssignment> recent = driverAssignmentRepository
                .findRecentTripsByDriverProfileId(profile.getId(), PageRequest.of(0, 15))
                .getContent();

        List<CompanyDriverDetailResponse.RecentTripItem> recentTrips = recent.stream().map(a -> {
            Trip t = a.getTrip();
            String assignStatus = t.getStatus() == TripStatus.COMPLETED ? "COMPLETED" : a.getAssignmentStatus().name();
            return CompanyDriverDetailResponse.RecentTripItem.builder()
                    .tripId(t.getId())
                    .tripCode(t.getTripCode())
                    .routeName(t.getRoute().getName())
                    .departureAt(t.getDepartureAt())
                    .expectedArrivalAt(t.getExpectedArrivalAt())
                    .tripStatus(t.getStatus())
                    .assignmentStatus(assignStatus)
                    .build();
        }).toList();

        return CompanyDriverDetailResponse.builder()
                .driver(toDriverResponse(profile, tripCount30))
                .recentTrips(recentTrips)
                .build();
    }

    @Override
    @Transactional
    public CompanyDriverCredentialResponse createDriver(UUID companyId, CreateCompanyDriverRequest request) {
        BusCompany company = busCompanyRepository.findById(companyId)
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy nhà xe"));

        String phone = NormalizationUtils.normalizePhone(request.getPhone());
        String email = NormalizationUtils.normalizeEmail(request.getEmail());
        String licenseNo = request.getLicenseNumber().trim().toUpperCase();

        if (userRepository.existsByPhone(phone)) {
            throw ApplicationException.conflict("Số điện thoại đã được đăng ký");
        }
        if (email != null && userRepository.existsByEmailIgnoreCase(email)) {
            throw ApplicationException.conflict("Email đã được đăng ký");
        }
        if (driverProfileRepository.existsByLicenseNumberIgnoreCase(licenseNo)) {
            throw ApplicationException.conflict("Số giấy phép lái xe đã tồn tại trong hệ thống");
        }

        String tempPassword = generateTemporaryPassword();

        UserAccount user = new UserAccount();
        user.setFullName(request.getFullName().trim());
        user.setPhone(phone);
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(tempPassword));
        user.setAccountStatus(UserAccountStatus.ACTIVE);
        user = userRepository.saveAndFlush(user);

        CompanyMember member = new CompanyMember();
        member.setCompany(company);
        member.setUser(user);
        member.setStatus(CompanyMemberStatus.ACTIVE);
        member = companyMemberRepository.saveAndFlush(member);

        companyMemberRoleRepository.saveAndFlush(new CompanyMemberRole(member, CompanyMemberRoleType.DRIVER));

        DriverProfile profile = new DriverProfile();
        profile.setMembership(member);
        profile.setEmployeeCode(trimOrNull(request.getEmployeeCode()));
        profile.setLicenseNumber(licenseNo);
        profile.setLicenseClass(request.getLicenseClass().name());
        profile.setLicenseExpiresOn(request.getLicenseExpiresOn());
        profile.setStatus(DriverProfileStatus.ACTIVE);
        profile = driverProfileRepository.saveAndFlush(profile);

        return CompanyDriverCredentialResponse.builder()
                .driver(toDriverResponse(profile, 0L))
                .temporaryPassword(tempPassword)
                .build();
    }

    @Override
    @Transactional
    public CompanyDriverResponse updateDriver(UUID companyId, UUID driverUserId, UpdateCompanyDriverRequest request) {
        DriverProfile profile = driverProfileRepository.findByCompanyIdAndUserId(companyId, driverUserId)
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy tài xế"));
        UserAccount user = profile.getMembership().getUser();

        if (request.getFullName() != null && !request.getFullName().isBlank()) {
            user.setFullName(request.getFullName().trim());
        }
        if (request.getPhone() != null && !request.getPhone().isBlank()) {
            String phone = NormalizationUtils.normalizePhone(request.getPhone());
            if (!phone.equals(user.getPhone()) && userRepository.existsByPhone(phone)) {
                throw ApplicationException.conflict("Số điện thoại đã được sử dụng");
            }
            user.setPhone(phone);
        }
        if (request.getEmail() != null) {
            String email = NormalizationUtils.normalizeEmail(request.getEmail());
            if (email != null && !email.equalsIgnoreCase(user.getEmail()) && userRepository.existsByEmailIgnoreCase(email)) {
                throw ApplicationException.conflict("Email đã được sử dụng");
            }
            user.setEmail(email);
        }
        if (request.getEmployeeCode() != null) {
            profile.setEmployeeCode(trimOrNull(request.getEmployeeCode()));
        }
        if (request.getLicenseNumber() != null && !request.getLicenseNumber().isBlank()) {
            String licenseNo = request.getLicenseNumber().trim().toUpperCase();
            if (driverProfileRepository.existsByLicenseNumberIgnoreCaseAndIdNot(licenseNo, profile.getId())) {
                throw ApplicationException.conflict("Số giấy phép lái xe đã tồn tại");
            }
            profile.setLicenseNumber(licenseNo);
        }
        if (request.getLicenseClass() != null) {
            profile.setLicenseClass(request.getLicenseClass().name());
        }
        if (request.getLicenseExpiresOn() != null) {
            profile.setLicenseExpiresOn(request.getLicenseExpiresOn());
        }

        userRepository.saveAndFlush(user);
        driverProfileRepository.saveAndFlush(profile);

        return toDriverResponse(profile, 0L);
    }

    @Override
    @Transactional
    public CompanyDriverResponse updateDriverStatus(UUID companyId, UUID driverUserId, UpdateCompanyDriverStatusRequest request) {
        DriverProfile profile = driverProfileRepository.findByCompanyIdAndUserId(companyId, driverUserId)
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy tài xế"));
        CompanyMember member = profile.getMembership();
        UserAccount user = member.getUser();

        if (request.getStatus() == CompanyDriverStatus.ACTIVE) {
            if (user.getAccountStatus() != UserAccountStatus.ACTIVE || member.getStatus() != CompanyMemberStatus.ACTIVE) {
                throw ApplicationException.conflict("Không thể mở khóa tài xế khi tài khoản hoặc tư cách thành viên đang bị khóa");
            }
            profile.setStatus(DriverProfileStatus.ACTIVE);
        } else {
            profile.setStatus(DriverProfileStatus.SUSPENDED);
        }
        profile.setStatusNote(trimOrNull(request.getNote()));
        driverProfileRepository.saveAndFlush(profile);
        if (profile.getStatus() == DriverProfileStatus.SUSPENDED) {
            // Thu hồi phiên đang mở để tài xế bị khóa không tự gia hạn đăng nhập (AC-13.1.1).
            authSessionRepository.revokeAllByUserId(user.getId(), OffsetDateTime.now(ZoneOffset.UTC));
        }

        return toDriverResponse(profile, 0L);
    }

    @Override
    @Transactional
    public CompanyDriverCredentialResponse resetPassword(UUID companyId, UUID driverUserId, ResetCompanyDriverPasswordRequest request) {
        DriverProfile profile = driverProfileRepository.findByCompanyIdAndUserId(companyId, driverUserId)
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy tài xế"));
        UserAccount user = profile.getMembership().getUser();

        String tempPassword = generateTemporaryPassword();
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);

        user.setPasswordHash(passwordEncoder.encode(tempPassword));
        user.setPasswordResetAt(now);
        user.setPasswordResetNote(request != null ? trimOrNull(request.getNote()) : "Admin đặt lại mật khẩu");
        userRepository.saveAndFlush(user);

        // Revoke all active refresh sessions immediately
        authSessionRepository.revokeAllByUserId(user.getId(), now);

        return CompanyDriverCredentialResponse.builder()
                .driver(toDriverResponse(profile, 0L))
                .temporaryPassword(tempPassword)
                .build();
    }

    public CompanyDriverResponse toDriverResponse(DriverProfile dp, long tripCount30Days) {
        CompanyMember member = dp.getMembership();
        UserAccount user = member.getUser();
        BusCompany company = member.getCompany();
        return CompanyDriverResponse.builder()
                .driverId(user.getId())
                .driverProfileId(dp.getId())
                .companyId(company.getId())
                .companyName(company.getName())
                .fullName(user.getFullName())
                .phone(user.getPhone())
                .email(user.getEmail())
                .employeeCode(dp.getEmployeeCode())
                .licenseNumber(dp.getLicenseNumber())
                .licenseClass(dp.getLicenseClass())
                .licenseExpiresOn(dp.getLicenseExpiresOn())
                .status(dp.getStatus() == DriverProfileStatus.ACTIVE
                        ? CompanyDriverStatus.ACTIVE
                        : CompanyDriverStatus.LOCKED)
                .statusNote(dp.getStatusNote())
                .tripCount30Days(tripCount30Days)
                .passwordResetAt(user.getPasswordResetAt())
                .createdAt(dp.getCreatedAt())
                .build();
    }

    private DriverProfileStatus toProfileStatus(CompanyDriverStatus status) {
        if (status == null) return null;
        return status == CompanyDriverStatus.ACTIVE ? DriverProfileStatus.ACTIVE : DriverProfileStatus.SUSPENDED;
    }

    private String generateTemporaryPassword() {
        StringBuilder sb = new StringBuilder(12);
        for (int i = 0; i < 12; i++) {
            sb.append(TEMP_PWD_CHARS.charAt(SECURE_RANDOM.nextInt(TEMP_PWD_CHARS.length())));
        }
        return sb.toString();
    }

    private String trimOrNull(String val) {
        return (val != null && !val.isBlank()) ? val.trim() : null;
    }
}
