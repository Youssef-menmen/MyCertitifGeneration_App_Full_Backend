package com.emsi.certgen.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.emsi.certgen.dto.AdminDto;
import com.emsi.certgen.dto.AuthDtos.ChangePasswordRequest;
import com.emsi.certgen.dto.AuthDtos.ForgotPasswordRequest;
import com.emsi.certgen.dto.AuthDtos.LoginRequest;
import com.emsi.certgen.dto.AuthDtos.LoginResponse;
import com.emsi.certgen.dto.AuthDtos.MessageResponse;
import com.emsi.certgen.dto.AuthDtos.ResetPasswordRequest;
import com.emsi.certgen.dto.AuthDtos.UpdateProfileRequest;
import com.emsi.certgen.security.CurrentAdmin;
import com.emsi.certgen.service.AuthService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest req) {
        return authService.login(req);
    }

    @PostMapping("/forgot-password")
    public MessageResponse forgot(@Valid @RequestBody ForgotPasswordRequest req) {
        authService.forgotPassword(req.email());
        return new MessageResponse("Si un compte correspond à cette adresse, un email de réinitialisation a été envoyé.");
    }

    @PostMapping("/reset-password")
    public MessageResponse reset(@Valid @RequestBody ResetPasswordRequest req) {
        authService.resetPassword(req);
        return new MessageResponse("Mot de passe modifié. Vous pouvez vous connecter.");
    }

    @GetMapping("/me")
    public AdminDto me() {
        return authService.me(CurrentAdmin.get().id());
    }

    @PutMapping("/me")
    public AdminDto updateProfile(@Valid @RequestBody UpdateProfileRequest req) {
        return authService.updateProfile(CurrentAdmin.get().id(), req);
    }

    @PutMapping("/me/password")
    public LoginResponse changePassword(@Valid @RequestBody ChangePasswordRequest req) {
        return authService.changePassword(CurrentAdmin.get().id(), req);
    }
}
