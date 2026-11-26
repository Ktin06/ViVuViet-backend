package com.example.vivuviet.service.admin;

import com.example.vivuviet.dto.request.admin.CreateCompanyAdminRequest;
import com.example.vivuviet.dto.request.admin.ResetCompanyAdminPasswordRequest;
import com.example.vivuviet.dto.request.admin.UpdateCompanyAdminRequest;
import com.example.vivuviet.dto.request.admin.UpdateCompanyAdminStatusRequest;
import com.example.vivuviet.dto.response.PageResponse;
import com.example.vivuviet.dto.response.admin.CompanyAdminCredentialResponse;
import com.example.vivuviet.dto.response.admin.CompanyAdminListResponse;
import com.example.vivuviet.dto.response.admin.CompanyAdminResponse;
import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.entity.company.CompanyMember;
import com.example.vivuviet.entity.company.CompanyMemberRole;
import com.example.vivuviet.exception.ApplicationException;
import com.example.vivuviet.repository.auth.AuthSessionRepository;
import com.example.vivuviet.repository.auth.UserRepository;
import com.example.vivuviet.repository.company.BusCompanyRepository;
import com.example.vivuviet.repository.company.CompanyMemberRepository;
import com.example.vivuviet.repository.company.CompanyMemberRoleRepository;
import com.example.vivuviet.util.Enums.*;
import com.example.vivuviet.util.NormalizationUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CompanyAdminServiceImpl implements CompanyAdminService {

    private static final String TEMP_PWD_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789@#!";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final CompanyMemberRepository companyMemberRepository;
    private final CompanyMemberRoleRepository companyMemberRoleRepository;
    private final BusCompanyRepository busCompanyRepository;
    private final UserRepository userRepository;
    private final AuthSessionRepository authSessionRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional(readOnly = true)
    public CompanyAdminListResponse listAdmins(
            UUID companyId, String q, CompanyMemberStatus status, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);

        List<CompanyMember> allAdmins = companyMemberRepository.findCompanyAdmins(companyId, null, null);
        List<CompanyMember> filtered = companyMemberRepository.findCompanyAdmins(
                companyId, status, NormalizationUtils.toLikePattern(q));

        int totalElements = filtered.size();
        int totalPages = Math.max(1, (int) Math.ceil((double) totalElements / safeSize));
        int start = Math.min(safePage * safeSize, totalElements);
        int end = Math.min(start + safeSize, totalElements);

        List<CompanyAdminResponse> content = filtered.subList(start, end).stream()
                .map(this::toAdminResponse)
                .toList();

        long active = allAdmins.stream().filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE).count();
        long suspended = allAdmins.stream().filter(m -> m.getStatus() == CompanyMemberStatus.SUSPENDED).count();

        return CompanyAdminListResponse.builder()
                .page(PageResponse.<CompanyAdminResponse>builder()
                        .content(content)
                        .page(safePage)
                        .size(safeSize)
                        .totalElements(totalElements)
                        .totalPages(totalPages)
                        .first(safePage == 0)
                        .last(safePage >= totalPages - 1)
                        .build())
                .summary(CompanyAdminListResponse.Summary.builder()
                        .total(allAdmins.size())
                        .active(active)
                        .suspended(suspended)
                        .build())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyAdminResponse getAdmin(UUID companyId, UUID adminUserId) {
        CompanyMember member = companyMemberRepository.findCompanyAdminByUserId(companyId, adminUserId)
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy tài khoản quản trị viên"));
        return toAdminResponse(member);
    }

    @Override
    @Transactional
    public CompanyAdminCredentialResponse createAdmin(UUID companyId, CreateCompanyAdminRequest request) {
        BusCompany company = busCompanyRepository.findById(companyId)
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy nhà xe"));

        String phone = NormalizationUtils.normalizePhone(request.getPhone());
        String email = NormalizationUtils.normalizeEmail(request.getEmail());
        if (phone == null && email == null) {
            throw ApplicationException.badRequest("Cần nhập ít nhất email hoặc số điện thoại");
        }
        if (phone != null && userRepository.existsByPhone(phone)) {
            throw ApplicationException.conflict("Số điện thoại đã được đăng ký");
        }
        if (email != null && userRepository.existsByEmailIgnoreCase(email)) {
            throw ApplicationException.conflict("Email đã được đăng ký");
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

        companyMemberRoleRepository.saveAndFlush(new CompanyMemberRole(member, CompanyMemberRoleType.COMPANY_ADMIN));

        return CompanyAdminCredentialResponse.builder()
                .admin(toAdminResponse(member))
                .temporaryPassword(tempPassword)
                .build();
    }

    @Override
    @Transactional
    public CompanyAdminResponse updateAdmin(UUID companyId, UUID adminUserId, UpdateCompanyAdminRequest request) {
        CompanyMember member = companyMemberRepository.findCompanyAdminByUserId(companyId, adminUserId)
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy tài khoản quản trị viên"));
        UserAccount user = member.getUser();

        if (request.getFullName() != null && !request.getFullName().isBlank()) {
            user.setFullName(request.getFullName().trim());
        }
        if (request.getPhone() != null) {
            String phone = NormalizationUtils.normalizePhone(request.getPhone());
            if (phone != null && !phone.equals(user.getPhone()) && userRepository.existsByPhone(phone)) {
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
        if (user.getPhone() == null && user.getEmail() == null) {
            throw ApplicationException.badRequest("Tài khoản phải giữ ít nhất email hoặc số điện thoại");
        }
        userRepository.saveAndFlush(user);
        return toAdminResponse(member);
    }

    @Override
    @Transactional
    public CompanyAdminResponse updateAdminStatus(
            UUID companyId, UUID adminUserId, UpdateCompanyAdminStatusRequest request, UserAccount actor) {
        CompanyMember member = companyMemberRepository.findCompanyAdminByUserId(companyId, adminUserId)
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy tài khoản quản trị viên"));

        if (request.getStatus() == CompanyMemberStatus.SUSPENDED) {
            if (actor != null && actor.getId().equals(adminUserId)) {
                throw ApplicationException.conflict("Không thể tự khóa tài khoản quản trị của chính mình");
            }
            if (member.getStatus() == CompanyMemberStatus.ACTIVE
                    && companyMemberRepository.countActiveAdmins(companyId) <= 1) {
                throw ApplicationException.conflict("Nhà xe phải có ít nhất 1 quản trị viên đang hoạt động");
            }
            member.setStatus(CompanyMemberStatus.SUSPENDED);
            companyMemberRepository.saveAndFlush(member);
            authSessionRepository.revokeAllByUserId(adminUserId, OffsetDateTime.now(ZoneOffset.UTC));
        } else {
            if (member.getUser().getAccountStatus() != UserAccountStatus.ACTIVE) {
                throw ApplicationException.conflict("Không thể mở khóa khi tài khoản người dùng đang bị tạm ngừng");
            }
            member.setStatus(CompanyMemberStatus.ACTIVE);
            companyMemberRepository.saveAndFlush(member);
        }
        return toAdminResponse(member);
    }

    @Override
    @Transactional
    public CompanyAdminCredentialResponse resetPassword(
            UUID companyId, UUID adminUserId, ResetCompanyAdminPasswordRequest request) {
        CompanyMember member = companyMemberRepository.findCompanyAdminByUserId(companyId, adminUserId)
                .orElseThrow(() -> ApplicationException.notFound("Không tìm thấy tài khoản quản trị viên"));
        UserAccount user = member.getUser();

        String tempPassword = generateTemporaryPassword();
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);

        user.setPasswordHash(passwordEncoder.encode(tempPassword));
        user.setPasswordResetAt(now);
        user.setPasswordResetNote(request != null && request.getNote() != null && !request.getNote().isBlank()
                ? request.getNote().trim()
                : "Admin đặt lại mật khẩu");
        userRepository.saveAndFlush(user);
        authSessionRepository.revokeAllByUserId(user.getId(), now);

        return CompanyAdminCredentialResponse.builder()
                .admin(toAdminResponse(member))
                .temporaryPassword(tempPassword)
                .build();
    }

    private CompanyAdminResponse toAdminResponse(CompanyMember member) {
        UserAccount user = member.getUser();
        BusCompany company = member.getCompany();
        return CompanyAdminResponse.builder()
                .adminId(user.getId())
                .membershipId(member.getId())
                .companyId(company.getId())
                .companyName(company.getName())
                .fullName(user.getFullName())
                .phone(user.getPhone())
                .email(user.getEmail())
                .status(member.getStatus())
                .passwordResetAt(user.getPasswordResetAt())
                .createdAt(member.getCreatedAt())
                .build();
    }

    private String generateTemporaryPassword() {
        StringBuilder sb = new StringBuilder(12);
        for (int i = 0; i < 12; i++) {
            sb.append(TEMP_PWD_CHARS.charAt(SECURE_RANDOM.nextInt(TEMP_PWD_CHARS.length())));
        }
        return sb.toString();
    }
}
