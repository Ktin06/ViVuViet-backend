package com.example.vivuviet.security;

import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.util.Enums.CompanyMemberRoleType;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component("companyAuth")
public class CompanyAuthorization {

    public boolean isAdmin(Authentication authentication, UUID companyId) {
        return hasAuthority(authentication, CompanyMemberRoleType.COMPANY_ADMIN.name() + ":" + companyId);
    }

    public boolean isDriver(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) return false;
        String prefix = CompanyMemberRoleType.DRIVER.name() + ":";
        return authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().startsWith(prefix));
    }

    public static UserAccount requireUser(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserAccount user)) {
            throw new IllegalStateException("Authenticated user not found in security context");
        }
        return user;
    }

    private boolean hasAuthority(Authentication authentication, String expected) {
        if (authentication == null || !authentication.isAuthenticated()) return false;
        return authentication.getAuthorities().stream()
                .anyMatch(a -> expected.equals(a.getAuthority()));
    }
}
