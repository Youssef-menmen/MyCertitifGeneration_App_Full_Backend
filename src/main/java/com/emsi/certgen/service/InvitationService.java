package com.emsi.certgen.service;

import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.emsi.certgen.config.AppProperties;
import com.emsi.certgen.dto.AdminDto;
import com.emsi.certgen.dto.AuthDtos.LoginResponse;
import com.emsi.certgen.dto.InvitationDtos.AcceptInvitationRequest;
import com.emsi.certgen.dto.InvitationDtos.CreateInvitationRequest;
import com.emsi.certgen.dto.InvitationDtos.InvitationDto;
import com.emsi.certgen.dto.InvitationDtos.PublicInvitationDto;
import com.emsi.certgen.dto.InvitationDtos.SendInvitationResponse;
import com.emsi.certgen.entity.Admin;
import com.emsi.certgen.entity.Invitation;
import com.emsi.certgen.entity.Role;
import com.emsi.certgen.exception.ApiException;
import com.emsi.certgen.repository.AdminRepository;
import com.emsi.certgen.repository.InvitationRepository;
import com.emsi.certgen.security.JwtService;

/**
 * Invitations d'administrateurs : le super admin saisit un email, la personne reçoit un lien
 * (valable 7 jours par défaut) et crée elle-même son compte. Le nom d'utilisateur est généré
 * automatiquement à partir de l'email (la connexion se fait avec l'email).
 */
@Service
public class InvitationService {

    private static final Logger log = LoggerFactory.getLogger(InvitationService.class);

    private final InvitationRepository invitationRepository;
    private final AdminRepository adminRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final BrevoClient mailClient;
    private final AppProperties props;

    public InvitationService(InvitationRepository invitationRepository, AdminRepository adminRepository,
                             PasswordEncoder passwordEncoder, JwtService jwtService, BrevoClient mailClient,
                             AppProperties props) {
        this.invitationRepository = invitationRepository;
        this.adminRepository = adminRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.mailClient = mailClient;
        this.props = props;
    }

    /* ------------------------- Super admin ------------------------- */

    @Transactional
    public SendInvitationResponse create(Long currentAdminId, CreateInvitationRequest req) {
        String email = req.email().trim();
        if (adminRepository.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("Un administrateur utilise déjà cet email.");
        }
        Admin inviter = adminRepository.findById(currentAdminId)
                .orElseThrow(() -> ApiException.unauthorized("Compte introuvable."));
        // Une seule invitation active par email : les précédentes sont annulées.
        revokePendingFor(email);

        Invitation invitation = new Invitation();
        invitation.setEmail(email);
        invitation.setFullName(req.fullName() == null || req.fullName().isBlank() ? null : req.fullName().trim());
        invitation.setCreatedBy(inviter);
        invitation.setCreatedByUsername(inviter.getUsername());
        String token = applyNewToken(invitation);
        invitation = invitationRepository.save(invitation);
        return send(invitation, token, inviter.displayName());
    }

    @Transactional(readOnly = true)
    public List<InvitationDto> listPending() {
        return invitationRepository.findAllByAcceptedAtIsNullAndRevokedAtIsNullOrderByCreatedAtDesc().stream()
                .map(InvitationDto::from).toList();
    }

    /** Nouveau lien (l'ancien ne fonctionne plus) et nouvelle durée de validité. */
    @Transactional
    public SendInvitationResponse resend(Long id, Long currentAdminId) {
        Invitation invitation = loadPending(id);
        if (adminRepository.existsByEmailIgnoreCase(invitation.getEmail())) {
            invitation.setRevokedAt(LocalDateTime.now());
            invitationRepository.save(invitation);
            throw ApiException.conflict("Un administrateur utilise déjà cet email : l'invitation a été annulée.");
        }
        String inviterName = adminRepository.findById(currentAdminId).map(Admin::displayName).orElse("Le super administrateur");
        String token = applyNewToken(invitation);
        invitation = invitationRepository.save(invitation);
        return send(invitation, token, inviterName);
    }

    @Transactional
    public void revoke(Long id) {
        Invitation invitation = loadPending(id);
        invitation.setRevokedAt(LocalDateTime.now());
        invitationRepository.save(invitation);
    }

    private Invitation loadPending(Long id) {
        Invitation invitation = invitationRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Invitation introuvable."));
        if (!invitation.isPending()) {
            throw ApiException.badRequest("Cette invitation a déjà été utilisée ou annulée.");
        }
        return invitation;
    }

    private void revokePendingFor(String email) {
        List<Invitation> pending = invitationRepository.findAllByEmailIgnoreCaseAndAcceptedAtIsNullAndRevokedAtIsNull(email);
        pending.forEach(i -> i.setRevokedAt(LocalDateTime.now()));
        invitationRepository.saveAll(pending);
    }

    private String applyNewToken(Invitation invitation) {
        String token = TokenUtils.randomToken();
        invitation.setTokenHash(TokenUtils.sha256(token));
        invitation.setExpiresAt(LocalDateTime.now().plusHours(props.invitationValidityHours()));
        return token;
    }

    private SendInvitationResponse send(Invitation invitation, String token, String inviterName) {
        String link = props.frontendBaseUrl() + "/invitation?token=" + token;
        long hours = props.invitationValidityHours();
        BrevoClient.Result result = mailClient.send(new BrevoClient.Mail(
                invitation.getEmail(), invitation.getFullName(),
                "Invitation : générateur de certificats EMSI",
                EmailTemplates.invitationText(invitation.getFullName(), inviterName, link, hours),
                EmailTemplates.invitationHtml(invitation.getFullName(), inviterName, link, hours)));
        if (!result.success()) {
            log.warn("Invitation non envoyée à {} : {}", invitation.getEmail(), result.error());
        }
        return new SendInvitationResponse(InvitationDto.from(invitation), result.success(), result.error(), link);
    }

    /* ------------------------- Public (lien reçu) ------------------------- */

    private Invitation loadValid(String token) {
        if (token == null || token.isBlank()) {
            throw ApiException.badRequest("Lien d'invitation incomplet.");
        }
        Invitation invitation = invitationRepository.findByTokenHash(TokenUtils.sha256(token.trim()))
                .orElseThrow(() -> ApiException.badRequest("Ce lien d'invitation n'est pas valide."));
        if (invitation.getAcceptedAt() != null) {
            throw ApiException.badRequest("Cette invitation a déjà été utilisée. Connectez-vous avec votre email.");
        }
        if (invitation.getRevokedAt() != null) {
            throw ApiException.badRequest("Cette invitation a été annulée ou remplacée par une plus récente.");
        }
        if (invitation.isExpired()) {
            throw ApiException.badRequest("Cette invitation a expiré. Demandez-en une nouvelle au super administrateur.");
        }
        return invitation;
    }

    @Transactional(readOnly = true)
    public PublicInvitationDto check(String token) {
        Invitation invitation = loadValid(token);
        return new PublicInvitationDto(invitation.getEmail(), invitation.getFullName(), invitation.getExpiresAt());
    }

    /** Crée le compte, consomme l'invitation et connecte directement la personne. */
    @Transactional
    public LoginResponse accept(AcceptInvitationRequest req) {
        Invitation invitation = loadValid(req.token());
        String email = req.email().trim();
        if (adminRepository.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("Un compte existe déjà avec cet email. Connectez-vous ou utilisez un autre email.");
        }
        PasswordPolicy.check(req.password());

        Admin admin = new Admin();
        admin.setUsername(uniqueUsername(email));
        admin.setEmail(email);
        admin.setFullName((req.prenom().trim() + " " + req.nom().trim()).trim());
        admin.setRole(Role.ADMIN);
        admin.setPasswordHash(passwordEncoder.encode(req.password()));
        admin.setMustChangePassword(false);
        admin.setLastLoginAt(LocalDateTime.now());
        admin = adminRepository.save(admin);

        invitation.setAcceptedAt(LocalDateTime.now());
        invitationRepository.save(invitation);
        if (!email.equalsIgnoreCase(invitation.getEmail())) {
            revokePendingFor(email);
        }
        log.info("Invitation acceptée : compte {} créé pour {}", admin.getUsername(), email);

        JwtService.IssuedToken token = jwtService.issue(admin);
        return new LoginResponse(token.token(), token.expiresAt(), AdminDto.from(admin));
    }

    /** « Sara.Benali@emsi.ma » -> « sara.benali » (puis « sara.benali2 »… si déjà pris). */
    String uniqueUsername(String email) {
        String local = email.contains("@") ? email.substring(0, email.indexOf('@')) : email;
        String base = Normalizer.normalize(local, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9._-]", "")
                .replaceAll("^[._-]+|[._-]+$", "");
        if (base.length() < 3) {
            base = "admin" + base;
        }
        if (base.length() > 70) {
            base = base.substring(0, 70);
        }
        String candidate = base;
        int n = 2;
        while (adminRepository.existsByUsernameIgnoreCase(candidate)) {
            candidate = base + n++;
        }
        return candidate;
    }
}
