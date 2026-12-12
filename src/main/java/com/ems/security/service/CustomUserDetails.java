package com.ems.security.service;

import com.ems.entity.AccessRole;
import com.ems.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

@RequiredArgsConstructor
public class CustomUserDetails implements UserDetails {

    private final User user;

    /** True while the account is temporarily locked after failed logins. */
    private final boolean locked;

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        Set<String> authorities = new LinkedHashSet<>();

        // Keep the existing role authority during the staged migration.
        if (user.getRole() != null) {
            authorities.add(user.getRole().name());
        }

        if (user.getAccessRoles() != null) {
            for (AccessRole role : user.getAccessRoles()) {
                if (role.getBundles() == null) {
                    continue;
                }
                role.getBundles().stream()
                        .filter(bundle -> bundle.getPermissions() != null)
                        .flatMap(bundle -> bundle.getPermissions().stream())
                        .map(permission -> permission.getCode())
                        .forEach(authorities::add);
            }
        }

        return authorities.stream()
                .map(SimpleGrantedAuthority::new)
                .toList();
    }

    @Override
    public String getPassword() {
        return user.getPassword();
    }

    @Override
    public String getUsername() {
        return user.getUsername();
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return !locked;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return Boolean.TRUE.equals(user.getEnabled());
    }
}