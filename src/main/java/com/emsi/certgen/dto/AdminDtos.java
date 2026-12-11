package com.emsi.certgen.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Gestion des admins (super admin). */
public final class AdminDtos {

    private AdminDtos() {}

    public static final String USERNAME_REGEX = "^[A-Za-z0-9._-]{3,80}$";

    public record CreateAdminRequest(
            @NotBlank(message = "Nom d'utilisateur requis")
            @Pattern(regexp = USERNAME_REGEX, message = "Nom d'utilisateur : 3 à 80 caractères (lettres, chiffres, . _ -)")
            String username,
            @Size(max = 150) String fullName,
            @NotBlank(message = "Email requis") @Email(message = "Email invalide") @Size(max = 190) String email,
            @NotBlank(message = "Mot de passe initial requis") String password,
            Boolean sendWelcomeEmail) {}

    public record UpdateAdminRequest(
            @NotBlank(message = "Nom d'utilisateur requis")
            @Pattern(regexp = USERNAME_REGEX, message = "Nom d'utilisateur : 3 à 80 caractères (lettres, chiffres, . _ -)")
            String username,
            @Size(max = 150) String fullName,
            @NotBlank(message = "Email requis") @Email(message = "Email invalide") @Size(max = 190) String email) {}

    public record ResetAdminPasswordRequest(@NotBlank(message = "Nouveau mot de passe requis") String newPassword) {}

    public record CreateAdminResponse(AdminDto admin, boolean welcomeEmailSent, String welcomeEmailError) {}
}
