package com.emsi.certgen;

import java.util.TimeZone;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * API du générateur de certificats EMSI.
 * L'utilisateur Spring par défaut est désactivé : l'authentification passe par JWT.
 */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@ConfigurationPropertiesScan
public class CertGenApplication {

    public static void main(String[] args) {
        // Toutes les dates sont manipulées en UTC (sérialisées avec le suffixe Z).
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(CertGenApplication.class, args);
    }
}
