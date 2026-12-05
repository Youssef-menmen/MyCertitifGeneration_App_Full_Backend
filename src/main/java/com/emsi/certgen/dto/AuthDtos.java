package com.emsi.certgen.dto;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonFormat;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** DTO d'authentification et de profil. */
public final class AuthDtos {

    private AuthDtos() {}

    /** identifier = username OU email. */
    public record LoginRequest(@NotBlank(message = "Identifiant requis") String identifier,
                               @NotBlank(message = "Mot de passe requis") String password) {}

    public record LoginResponse(String token,
                                @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = Dates.JSON_PATTERN) LocalDateTime expiresAt,
                                AdminDto admin) {}

    public record ForgotPasswordRequest(@NotBlank(message = "Email requis") String email) {}

    public record ResetPasswordRequest(@NotBlank(message = "Jeton requis") String token,
                                       @NotBlank(message = "Nouveau mot de passe requis") String newPassword) {}

    public record ChangePasswordRequest(@NotBlank(message = "Mot de passe actuel requis") String currentPassword,
                                        @NotBlank(message = "Nouveau mot de passe requis") String newPassword) {}

    public record UpdateProfileRequest(@Size(max = 150) String fullName,
                                       @Email(message = "Email invalide") @Size(max = 190) String email) {}

    public record MessageResponse(String message) {}
}
