package com.emsi.certgen.security;

import java.io.IOException;
import java.time.ZoneOffset;
import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.emsi.certgen.entity.Admin;
import com.emsi.certgen.repository.AdminRepository;

import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Lit "Authorization: Bearer <jwt>", vérifie le jeton puis recharge l'admin en base :
 * un admin supprimé, ou dont le mot de passe a changé après l'émission du jeton, est refusé.
 */
@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final AdminRepository adminRepository;

    public JwtAuthFilter(JwtService jwtService, AdminRepository adminRepository) {
        this.jwtService = jwtService;
        this.adminRepository = adminRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith("Bearer ")
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            Claims claims = jwtService.parse(header.substring(7).trim());
            if (claims != null) {
                authenticate(claims, request);
            }
        }
        chain.doFilter(request, response);
    }

    private void authenticate(Claims claims, HttpServletRequest request) {
        Long id;
        try {
            id = Long.valueOf(claims.getSubject());
        } catch (NumberFormatException e) {
            return;
        }
        Admin admin = adminRepository.findById(id).orElse(null);
        if (admin == null) {
            return;
        }
        if (admin.getPasswordChangedAt() != null && claims.getIssuedAt() != null) {
            long changed = admin.getPasswordChangedAt().toEpochSecond(ZoneOffset.UTC);
            long issued = claims.getIssuedAt().toInstant().getEpochSecond();
            if (issued < changed) {
                return; // jeton émis avant le dernier changement de mot de passe
            }
        }
        AuthenticatedAdmin principal = new AuthenticatedAdmin(admin.getId(), admin.getUsername(), admin.getRole());
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                principal, null, List.of(new SimpleGrantedAuthority("ROLE_" + admin.getRole().name())));
        SecurityContextHolder.getContext().setAuthentication(auth);
    }
}
