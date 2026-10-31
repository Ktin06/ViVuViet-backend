package com.example.vivuviet.security;

import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.repository.auth.BlacklistTokenRepository;
import com.example.vivuviet.repository.auth.UserRepository;
import com.example.vivuviet.repository.company.CompanyMemberRoleRepository;
import com.example.vivuviet.util.Enums.UserAccountStatus;
import com.example.vivuviet.util.NormalizationUtils;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final BlacklistTokenRepository blacklistTokenRepository;
    private final UserRepository userRepository;
    private final CompanyMemberRoleRepository companyMemberRoleRepository;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith(BEARER_PREFIX)
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            String rawToken = header.substring(BEARER_PREFIX.length()).trim();
            String tokenHash = NormalizationUtils.sha256Hex(rawToken);
            if (!blacklistTokenRepository.existsByTokenHash(tokenHash)) {
                jwtService.parseAndVerify(rawToken).ifPresent(parsed -> {
                    UserAccount user = userRepository.findById(parsed.userId()).orElse(null);
                    if (user != null && user.getAccountStatus() == UserAccountStatus.ACTIVE) {
                        List<SimpleGrantedAuthority> authorities = companyMemberRoleRepository
                                .findAllActiveRolesByUserId(user.getId()).stream()
                                .map(role -> new SimpleGrantedAuthority(
                                        role.getRole().name() + ":" + role.getMembership().getCompany().getId()))
                                .toList();
                        var auth = new UsernamePasswordAuthenticationToken(user, rawToken, authorities);
                        SecurityContextHolder.getContext().setAuthentication(auth);
                    }
                });
            }
        }
        filterChain.doFilter(request, response);
    }
}
