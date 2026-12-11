package com.emsi.certgen.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Propriétés applicatives (préfixe "app"). */
@ConfigurationProperties(prefix = "app")
public record AppProperties(Jwt jwt, Cors cors, String frontendUrl, SuperAdmin superadmin, ResetToken resetToken,
                            Invitation invitation) {

    public record Jwt(String secret, long expirationMs) {}

    public record Cors(String origins) {}

    public record SuperAdmin(String username, String email, String fullName, String initialPassword) {}

    public record ResetToken(long validityMinutes) {}

    /** Durée de validité d'un lien d'invitation (7 jours par défaut). */
    public record Invitation(long validityHours) {}

    public long invitationValidityHours() {
        long v = invitation == null ? 0 : invitation.validityHours();
        return v > 0 ? v : 168;
    }

    /** URL du frontend sans slash final. */
    public String frontendBaseUrl() {
        String url = frontendUrl == null || frontendUrl.isBlank() ? "http://localhost:3000" : frontendUrl.trim();
        while (url.endsWith("/")) {
            url = url.substring(0, url.length() - 1);
        }
        return url;
    }
}
