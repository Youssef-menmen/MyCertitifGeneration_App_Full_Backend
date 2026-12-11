package com.emsi.certgen.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.emsi.certgen.config.AppProperties;
import com.emsi.certgen.dto.AdminDto;
import com.emsi.certgen.dto.AdminDtos.CreateAdminRequest;
import com.emsi.certgen.dto.AdminDtos.CreateAdminResponse;
import com.emsi.certgen.dto.AdminDtos.UpdateAdminRequest;
import com.emsi.certgen.entity.Admin;
import com.emsi.certgen.entity.Role;
import com.emsi.certgen.exception.ApiException;
import com.emsi.certgen.repository.AdminRepository;
import com.emsi.certgen.repository.ExportHistoryRepository;
import com.emsi.certgen.repository.GeneratedCertificateRepository;
import com.emsi.certgen.repository.InvitationRepository;

/** Gestion des administrateurs (réservée au super admin). */
@Service
public class AdminService {

    private final AdminRepository adminRepository;
    private final ExportHistoryRepository exportRepository;
    private final GeneratedCertificateRepository certificateRepository;
    private final InvitationRepository invitationRepository;
    private final PasswordEncoder passwordEncoder;
    private final BrevoClient mailClient;
    private final AppProperties props;

    public AdminService(AdminRepository adminRepository, ExportHistoryRepository exportRepository,
                        GeneratedCertificateRepository certificateRepository,
                        InvitationRepository invitationRepository, PasswordEncoder passwordEncoder, BrevoClient mailClient, AppProperties props) {
        this.adminRepository = adminRepository;
        this.exportRepository = exportRepository;
        this.certificateRepository = certificateRepository;
        this.invitationRepository = invitationRepository;
        this.passwordEncoder = passwordEncoder;
        this.mailClient = mailClient;
        this.props = props;
    }

    @Transactional(readOnly = true)
    public List<AdminDto> list() {
        return adminRepository.findAllByOrderByCreatedAtAsc().stream().map(AdminDto::from).toList();
    }

    @Transactional(readOnly = true)
    public List<Admin> listEntities() {
        return adminRepository.findAllByOrderByCreatedAtAsc();
    }

    private void checkUnique(String username, String email, Long selfId) {
        adminRepository.findByUsernameIgnoreCase(username)
                .filter(a -> !a.getId().equals(selfId))
                .ifPresent(a -> {
                    throw ApiException.conflict("Ce nom d'utilisateur est déjà pris.");
                });
        adminRepository.findByEmailIgnoreCase(email)
                .filter(a -> !a.getId().equals(selfId))
                .ifPresent(a -> {
                    throw ApiException.conflict("Cet email est déjà utilisé.");
                });
    }

    @Transactional
    public CreateAdminResponse create(CreateAdminRequest req) {
        String username = req.username().trim();
        String email = req.email().trim();
        checkUnique(username, email, null);
        PasswordPolicy.check(req.password());

        Admin admin = new Admin();
        admin.setUsername(username);
        admin.setEmail(email);
        admin.setFullName(req.fullName() == null ? null : req.fullName().trim());
        admin.setRole(Role.ADMIN);
        admin.setPasswordHash(passwordEncoder.encode(req.password()));
        admin.setMustChangePassword(true);
        admin = adminRepository.save(admin);

        boolean sent = false;
        String error = null;
        if (req.sendWelcomeEmail() == null || req.sendWelcomeEmail()) {
            String site = props.frontendBaseUrl() + "/login";
            BrevoClient.Result result = mailClient.send(new BrevoClient.Mail(
                    email, admin.displayName(), "Bienvenue sur le générateur de certificats EMSI",
                    EmailTemplates.welcomeText(admin.displayName(), username, site),
                    EmailTemplates.welcomeHtml(admin.displayName(), username, site)));
            sent = result.success();
            error = result.error();
        }
        return new CreateAdminResponse(AdminDto.from(admin), sent, error);
    }

    @Transactional
    public AdminDto update(Long id, UpdateAdminRequest req) {
        Admin admin = adminRepository.findById(id).orElseThrow(() -> ApiException.notFound("Administrateur introuvable."));
        String username = req.username().trim();
        String email = req.email().trim();
        checkUnique(username, email, id);
        admin.setUsername(username);
        admin.setEmail(email);
        admin.setFullName(req.fullName() == null ? null : req.fullName().trim());
        return AdminDto.from(adminRepository.save(admin));
    }

    /** Définit un mot de passe temporaire : l'admin devra le changer à sa prochaine connexion. */
    @Transactional
    public AdminDto resetPassword(Long id, String newPassword) {
        Admin admin = adminRepository.findById(id).orElseThrow(() -> ApiException.notFound("Administrateur introuvable."));
        PasswordPolicy.check(newPassword);
        admin.setPasswordHash(passwordEncoder.encode(newPassword));
        admin.setMustChangePassword(true);
        admin.setPasswordChangedAt(LocalDateTime.now()); // déconnecte ses sessions en cours
        admin.setResetTokenHash(null);
        admin.setResetTokenExpiresAt(null);
        return AdminDto.from(adminRepository.save(admin));
    }

    /** L'historique est conservé : les lignes gardent le nom d'utilisateur de l'admin supprimé. */
    @Transactional
    public void delete(Long id, Long currentAdminId) {
        if (id.equals(currentAdminId)) {
            throw ApiException.badRequest("Vous ne pouvez pas supprimer votre propre compte.");
        }
        Admin admin = adminRepository.findById(id).orElseThrow(() -> ApiException.notFound("Administrateur introuvable."));
        if (admin.isSuperAdmin()) {
            throw ApiException.forbidden("Le super administrateur ne peut pas être supprimé.");
        }
        certificateRepository.detachAdmin(admin);
        exportRepository.detachAdmin(admin);
        invitationRepository.detachAdmin(admin);
        adminRepository.delete(admin);
    }
}
