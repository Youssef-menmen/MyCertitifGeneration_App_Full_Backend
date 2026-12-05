package com.emsi.certgen.service;

import com.emsi.certgen.exception.ApiException;

/** Règle : 8 caractères minimum, au moins une lettre et un chiffre. */
public final class PasswordPolicy {

    private PasswordPolicy() {}

    public static void check(String password) {
        if (password == null || password.length() < 8) {
            throw ApiException.badRequest("Le mot de passe doit contenir au moins 8 caractères.");
        }
        if (password.length() > 72) {
            throw ApiException.badRequest("Le mot de passe ne doit pas dépasser 72 caractères.");
        }
        if (!password.matches("(?s).*[A-Za-z].*") || !password.matches("(?s).*\\d.*")) {
            throw ApiException.badRequest("Le mot de passe doit contenir au moins une lettre et un chiffre.");
        }
    }
}
