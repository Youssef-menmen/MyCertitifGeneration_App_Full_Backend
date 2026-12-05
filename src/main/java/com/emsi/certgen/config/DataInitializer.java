package com.emsi.certgen.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.emsi.certgen.entity.Admin;
import com.emsi.certgen.entity.Role;
import com.emsi.certgen.repository.AdminRepository;
import com.emsi.certgen.service.TokenUtils;

/**
 * Crée le super admin au premier démarrage (par défaut : youssef.assid).
 * Mot de passe initial : SUPERADMIN_INITIAL_PASSWORD, sinon un mot de passe aléatoire
 * affiché UNE fois dans les logs. Il doit être changé à la première connexion.
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final AdminRepository adminRepository;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties props;

    public DataInitializer(AdminRepository adminRepository, PasswordEncoder passwordEncoder, AppProperties props) {
        this.adminRepository = adminRepository;
        this.passwordEncoder = passwordEncoder;
        this.props = props;
    }

    @Override
    @Transactional
    public void run(String... args) {
        AppProperties.SuperAdmin cfg = props.superadmin();
        String username = cfg == null || cfg.username() == null || cfg.username().isBlank()
                ? "youssef.assid" : cfg.username().trim();
        String email = cfg == null || cfg.email() == null || cfg.email().isBlank() ? null : cfg.email().trim();

        Admin existing = adminRepository.findByUsernameIgnoreCase(username).orElse(null);
        if (existing != null) {
            boolean changed = false;
            if (existing.getRole() != Role.SUPER_ADMIN) {
                existing.setRole(Role.SUPER_ADMIN);
                changed = true;
            }
            if (existing.getEmail() == null && email != null && !adminRepository.existsByEmailIgnoreCase(email)) {
                existing.setEmail(email);
                changed = true;
            }
            if (changed) {
                adminRepository.save(existing);
            }
            return;
        }

        String password = cfg == null || cfg.initialPassword() == null || cfg.initialPassword().isBlank()
                ? null : cfg.initialPassword();
        boolean generated = password == null;
        if (generated) {
            password = TokenUtils.randomPassword();
        }

        Admin admin = new Admin();
        admin.setUsername(username);
        admin.setFullName(cfg == null || cfg.fullName() == null || cfg.fullName().isBlank() ? "Super administrateur" : cfg.fullName().trim());
        admin.setEmail(email);
        admin.setRole(Role.SUPER_ADMIN);
        admin.setPasswordHash(passwordEncoder.encode(password));
        admin.setMustChangePassword(true);
        adminRepository.save(admin);

        if (generated) {
            log.warn("==========================================================");
            log.warn(" Super admin créé : {}", username);
            log.warn(" Mot de passe initial (à changer à la 1re connexion) : {}", password);
            log.warn("==========================================================");
        } else {
            log.info("Super admin créé : {} (mot de passe initial issu de SUPERADMIN_INITIAL_PASSWORD)", username);
        }
        if (email == null) {
            log.warn("SUPERADMIN_EMAIL non défini : « mot de passe oublié » indisponible pour {} tant qu'aucun email n'est renseigné.", username);
        }
    }
}
