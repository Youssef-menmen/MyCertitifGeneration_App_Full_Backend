package com.emsi.certgen.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.emsi.certgen.dto.AdminDto;
import com.emsi.certgen.dto.AdminDtos.CreateAdminRequest;
import com.emsi.certgen.dto.AdminDtos.CreateAdminResponse;
import com.emsi.certgen.dto.AdminDtos.ResetAdminPasswordRequest;
import com.emsi.certgen.dto.AdminDtos.UpdateAdminRequest;
import com.emsi.certgen.entity.Admin;
import com.emsi.certgen.security.CurrentAdmin;
import com.emsi.certgen.service.AdminService;
import com.emsi.certgen.service.CsvExporter;

import jakarta.validation.Valid;

/** Réservé au super admin (voir SecurityConfig). */
@RestController
@RequestMapping("/api/admins")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping
    public List<AdminDto> list() {
        return adminService.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CreateAdminResponse create(@Valid @RequestBody CreateAdminRequest req) {
        return adminService.create(req);
    }

    @PutMapping("/{id}")
    public AdminDto update(@PathVariable Long id, @Valid @RequestBody UpdateAdminRequest req) {
        return adminService.update(id, req);
    }

    @PostMapping("/{id}/reset-password")
    public AdminDto resetPassword(@PathVariable Long id, @Valid @RequestBody ResetAdminPasswordRequest req) {
        return adminService.resetPassword(id, req.newPassword());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        adminService.delete(id, CurrentAdmin.get().id());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/export.csv")
    public ResponseEntity<byte[]> exportCsv() {
        List<Admin> admins = adminService.listEntities();
        return CsvExporter.response("administrateurs.csv",
                List.of("Nom d'utilisateur", "Nom complet", "Email", "Rôle", "Créé le", "Dernière connexion"),
                admins.stream().map(a -> List.<Object>of(
                        a.getUsername(),
                        a.getFullName() == null ? "" : a.getFullName(),
                        a.getEmail() == null ? "" : a.getEmail(),
                        a.isSuperAdmin() ? "Super admin" : "Admin",
                        CsvExporter.date(a.getCreatedAt()),
                        CsvExporter.date(a.getLastLoginAt()))).toList());
    }
}
