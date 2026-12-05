package com.emsi.certgen.dto;

import java.time.LocalDateTime;

import com.emsi.certgen.entity.Invitation;
import com.fasterxml.jackson.annotation.JsonFormat;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Invitations : le super admin invite, la personne crée elle-même son compte. */
public final class InvitationDtos {

    private InvitationDtos() {}

    public record CreateInvitationRequest(
            @NotBlank(message = "Email requis") @Email(message = "Email invalide") @Size(max = 190) String email,
            @Size(max = 150) String fullName) {}

    public record InvitationDto(
            Long id,
            String email,
            String fullName,
            String createdByUsername,
            @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = Dates.JSON_PATTERN) LocalDateTime createdAt,
            @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = Dates.JSON_PATTERN) LocalDateTime expiresAt,
            boolean expired) {

        public static InvitationDto from(Invitation i) {
            return new InvitationDto(i.getId(), i.getEmail(), i.getFullName(), i.getCreatedByUsername(),
                    i.getCreatedAt(), i.getExpiresAt(), i.isExpired());
        }
    }

    /** inviteLink : permet au super admin de copier le lien si l'email n'arrive pas. */
    public record SendInvitationResponse(InvitationDto invitation, boolean emailSent, String emailError, String inviteLink) {}

    /** Informations affichées sur la page « Créer mon compte » (accès public via le jeton). */
    public record PublicInvitationDto(
            String email,
            String fullName,
            @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = Dates.JSON_PATTERN) LocalDateTime expiresAt) {}

    public record AcceptInvitationRequest(
            @NotBlank(message = "Lien d'invitation incomplet") String token,
            @NotBlank(message = "Prénom requis") @Size(max = 70, message = "Prénom trop long") String prenom,
            @NotBlank(message = "Nom requis") @Size(max = 70, message = "Nom trop long") String nom,
            @NotBlank(message = "Email requis") @Email(message = "Email invalide") @Size(max = 190) String email,
            @NotBlank(message = "Mot de passe requis") String password) {}
}
