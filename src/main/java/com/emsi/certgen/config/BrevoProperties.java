package com.emsi.certgen.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Propriétés Brevo (préfixe "brevo") : emails de compte (bienvenue, mot de passe oublié). */
@ConfigurationProperties(prefix = "brevo")
public record BrevoProperties(String apiKey, String fromEmail, String fromName, String baseUrl) {

    public boolean isConfigured() {
        return apiKey != null && !apiKey.isBlank() && fromEmail != null && !fromEmail.isBlank();
    }

    public String effectiveBaseUrl() {
        return baseUrl == null || baseUrl.isBlank() ? "https://api.brevo.com" : baseUrl.trim();
    }
}
