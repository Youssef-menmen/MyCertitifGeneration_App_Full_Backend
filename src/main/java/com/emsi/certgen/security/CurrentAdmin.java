package com.emsi.certgen.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import com.emsi.certgen.exception.ApiException;

public final class CurrentAdmin {

    private CurrentAdmin() {}

    public static AuthenticatedAdmin get() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AuthenticatedAdmin admin) {
            return admin;
        }
        throw ApiException.unauthorized("Session expirée, veuillez vous reconnecter.");
    }
}
