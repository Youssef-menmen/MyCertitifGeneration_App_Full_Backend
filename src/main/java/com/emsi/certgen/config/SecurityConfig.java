package com.emsi.certgen.config;

import java.util.Arrays;
import java.util.List;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.emsi.certgen.security.JwtAuthFilter;

@Configuration
public class SecurityConfig {

    private static final String SUPER_ADMIN = "SUPER_ADMIN";

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, JwtAuthFilter jwtAuthFilter) throws Exception {
        http
            .csrf(AbstractHttpConfigurer::disable)
            .cors(c -> {})
            .httpBasic(AbstractHttpConfigurer::disable)
            .formLogin(AbstractHttpConfigurer::disable)
            .logout(AbstractHttpConfigurer::disable)
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                .requestMatchers("/error").permitAll()
                .requestMatchers("/api/health", "/api/health/db").permitAll()
                .requestMatchers(HttpMethod.POST,
                        "/api/auth/login", "/api/auth/forgot-password", "/api/auth/reset-password",
                        "/api/invitations/accept").permitAll()
                // Lien d'invitation : vérification publique du jeton
                .requestMatchers(HttpMethod.GET, "/api/invitations/*").permitAll()
                // Super admin uniquement
                .requestMatchers("/api/admins", "/api/admins/**").hasRole(SUPER_ADMIN)
                .requestMatchers("/api/admin/stats", "/api/admin/students", "/api/admin/students/**").hasRole(SUPER_ADMIN)
                .requestMatchers(HttpMethod.GET, "/api/admin/exports", "/api/admin/exports/**").hasRole(SUPER_ADMIN)
                // Tout le reste : admin connecté
                .anyRequest().authenticated())
            .exceptionHandling(e -> e
                .authenticationEntryPoint((req, res, ex) -> {
                    res.setStatus(401);
                    res.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    res.setCharacterEncoding("UTF-8");
                    res.getWriter().write("{\"message\":\"Authentification requise\"}");
                })
                .accessDeniedHandler((req, res, ex) -> {
                    res.setStatus(403);
                    res.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    res.setCharacterEncoding("UTF-8");
                    res.getWriter().write("{\"message\":\"Accès réservé au super administrateur\"}");
                }))
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    /**
     * CORS : setAllowedOriginPatterns (compatible avec allowCredentials, y compris pour "*").
     * CORS_ORIGINS = liste séparée par des virgules, ex. https://emsi-certif.netlify.app
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource(AppProperties props) {
        String raw = props.cors() == null || props.cors().origins() == null ? "*" : props.cors().origins();
        List<String> origins = Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(s -> s.endsWith("/") ? s.substring(0, s.length() - 1) : s)
                .toList();
        if (origins.isEmpty() || origins.contains("*")) {
            origins = List.of("*");
        }
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOriginPatterns(origins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setExposedHeaders(List.of("Content-Disposition"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    /** Le filtre JWT ne doit tourner que dans la chaîne Spring Security (pas en double comme filtre servlet). */
    @Bean
    public FilterRegistrationBean<JwtAuthFilter> jwtFilterRegistration(JwtAuthFilter filter) {
        FilterRegistrationBean<JwtAuthFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
