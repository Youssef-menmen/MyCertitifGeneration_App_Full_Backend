package com.emsi.certgen.service;

import java.time.LocalDateTime;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.emsi.certgen.config.AppProperties;
import com.emsi.certgen.dto.AdminDto;
import com.emsi.certgen.dto.AuthDtos.ChangePasswordRequest;
import com.emsi.certgen.dto.AuthDtos.LoginRequest;
import com.emsi.certgen.dto.AuthDtos.LoginResponse;
import com.emsi.certgen.dto.AuthDtos.ResetPasswordRequest;
import com.emsi.certgen.dto.AuthDtos.UpdateProfileRequest;
import com.emsi.certgen.entity.Admin;
import com.emsi.certgen.exception.ApiException;
import com.emsi.certgen.repository.AdminRepository;
import com.emsi.certgen.security.JwtService;
import com.emsi.certgen.security.LoginAttemptService;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final String BAD_CREDENTIALS = "Identifiant ou mot de passe incorrect.";

    private final AdminRepository adminRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final LoginAttemptService loginAttempts;
    private final BrevoClient mailClient;
    private final AppProperties props;
    /** Empreinte factice : même temps de réponse que l'identifiant existe ou non. */
    private final String dummyHash;

    public AuthService(AdminRepository adminRepository, PasswordEncoder passwordEncoder, JwtService jwtService,
                       LoginAttemptService loginAttempts, BrevoClient mailClient, AppProperties props) {
        this.adminRepository = adminRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.loginAttempts = loginAttempts;
        this.mailClient = mailClient;
        this.props = props;
        this.dummyHash = passwordEncoder.encode(TokenUtils.randomToken());
    }

    private Optional<Admin> findByIdentifier(String identifier) {
        String id = identifier.trim();
        Optional<Admin> byUsername = adminRepository.findByUsernameIgnoreCase(id);
        return byUsername.isPresent() ? byUsername : adminRepository.findByEmailIgnoreCase(id);
    }

    @Transactional
    public LoginResponse login(LoginRequest req) {
        String identifier = req.identifier().trim();
        if (loginAttempts.isBlocked(identifier)) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,
                    "Trop de tentatives échouées. Réessayez dans 15 minutes.");
        }
        Optional<Admin> found = findByIdentifier(identifier);
        String hash = found.map(Admin::getPasswordHash).orElse(dummyHash);
        boolean ok = passwordEncoder.matches(req.password(), hash);
        if (found.isEmpty() || !ok) {
            loginAttempts.recordFailure(identifier);
            throw ApiException.unauthorized(BAD_CREDENTIALS);
        }
        loginAttempts.recordSuccess(identifier);
        Admin admin = found.get();
        admin.setLastLoginAt(LocalDateTime.now());
        return tokenFor(adminRepository.save(admin));
    }

    private LoginResponse tokenFor(Admin admin) {
        JwtService.IssuedToken token = jwtService.issue(admin);
        return new LoginResponse(token.token(), token.expiresAt(), AdminDto.from(admin));
    }

    /** Réponse identique que l'email existe ou non (pas d'énumération des comptes). */
    @Transactional
    public void forgotPassword(String email) {
        Optional<Admin> found = findByIdentifier(email);
        if (found.isEmpty() || found.get().getEmail() == null || found.get().getEmail().isBlank()) {
            log.info("Mot de passe oublié : aucun compte avec email pour « {} »", email);
            return;
        }
        Admin admin = found.get();
        String token = TokenUtils.randomToken();
        long validity = validityMinutes();
        admin.setResetTokenHash(TokenUtils.sha256(token));
        admin.setResetTokenExpiresAt(LocalDateTime.now().plusMinutes(validity));
        adminRepository.save(admin);

        String link = props.frontendBaseUrl() + "/reset-password?token=" + token;
        BrevoClient.Result result = mailClient.send(new BrevoClient.Mail(
                admin.getEmail(), admin.displayName(),
                "Réinitialisation de votre mot de passe - Certificats EMSI",
                EmailTemplates.resetPasswordText(admin.displayName(), link, validity),
                EmailTemplates.resetPasswordHtml(admin.displayName(), link, validity)));
        if (!result.success()) {
            log.error("Email de réinitialisation non envoyé à {} : {}", admin.getEmail(), result.error());
        }
    }

    private long validityMinutes() {
        long v = props.resetToken() == null ? 0 : props.resetToken().validityMinutes();
        return v > 0 ? v : 120;
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest req) {
        Admin admin = adminRepository.findByResetTokenHash(TokenUtils.sha256(req.token().trim()))
                .orElseThrow(() -> ApiException.badRequest("Lien invalide ou déjà utilisé."));
        if (admin.getResetTokenExpiresAt() == null || admin.getResetTokenExpiresAt().isBefore(LocalDateTime.now())) {
            admin.setResetTokenHash(null);
            admin.setResetTokenExpiresAt(null);
            adminRepository.save(admin);
            throw ApiException.badRequest("Ce lien a expiré. Faites une nouvelle demande.");
        }
        PasswordPolicy.check(req.newPassword());
        applyNewPassword(admin, req.newPassword());
        admin.setResetTokenHash(null);
        admin.setResetTokenExpiresAt(null);
        adminRepository.save(admin);
    }

    private void applyNewPassword(Admin admin, String password) {
        admin.setPasswordHash(passwordEncoder.encode(password));
        admin.setMustChangePassword(false);
        admin.setPasswordChangedAt(LocalDateTime.now());
    }

    @Transactional(readOnly = true)
    public AdminDto me(Long adminId) {
        return AdminDto.from(load(adminId));
    }

    @Transactional
    public AdminDto updateProfile(Long adminId, UpdateProfileRequest req) {
        Admin admin = load(adminId);
        if (req.email() != null && !req.email().isBlank()) {
            String email = req.email().trim();
            adminRepository.findByEmailIgnoreCase(email)
                    .filter(other -> !other.getId().equals(adminId))
                    .ifPresent(other -> {
                        throw ApiException.conflict("Cet email est déjà utilisé par un autre compte.");
                    });
            admin.setEmail(email);
        }
        if (req.fullName() != null) {
            admin.setFullName(req.fullName().trim());
        }
        return AdminDto.from(adminRepository.save(admin));
    }

    /** Retourne un nouveau jeton : les anciens sont invalidés par le changement de mot de passe. */
    @Transactional
    public LoginResponse changePassword(Long adminId, ChangePasswordRequest req) {
        Admin admin = load(adminId);
        if (!passwordEncoder.matches(req.currentPassword(), admin.getPasswordHash())) {
            throw ApiException.badRequest("Le mot de passe actuel est incorrect.");
        }
        if (req.currentPassword().equals(req.newPassword())) {
            throw ApiException.badRequest("Le nouveau mot de passe doit être différent de l'actuel.");
        }
        PasswordPolicy.check(req.newPassword());
        applyNewPassword(admin, req.newPassword());
        return tokenFor(adminRepository.save(admin));
    }

    private Admin load(Long id) {
        return adminRepository.findById(id).orElseThrow(() -> ApiException.unauthorized("Compte introuvable."));
    }
}
