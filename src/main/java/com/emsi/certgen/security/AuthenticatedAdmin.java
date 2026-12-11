package com.emsi.certgen.security;

import com.emsi.certgen.entity.Role;

/** Principal placé dans le SecurityContext après validation du JWT. */
public record AuthenticatedAdmin(Long id, String username, Role role) {

    public boolean isSuperAdmin() {
        return role == Role.SUPER_ADMIN;
    }
}
