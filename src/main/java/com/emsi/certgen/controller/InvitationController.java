package com.emsi.certgen.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.emsi.certgen.dto.AuthDtos.LoginResponse;
import com.emsi.certgen.dto.InvitationDtos.AcceptInvitationRequest;
import com.emsi.certgen.dto.InvitationDtos.CreateInvitationRequest;
import com.emsi.certgen.dto.InvitationDtos.InvitationDto;
import com.emsi.certgen.dto.InvitationDtos.PublicInvitationDto;
import com.emsi.certgen.dto.InvitationDtos.SendInvitationResponse;
import com.emsi.certgen.security.CurrentAdmin;
import com.emsi.certgen.service.InvitationService;

import jakarta.validation.Valid;

@RestController
public class InvitationController {

    private final InvitationService invitationService;

    public InvitationController(InvitationService invitationService) {
        this.invitationService = invitationService;
    }

    /* ----- Super admin (protégé par /api/admins/** dans SecurityConfig) ----- */

    @PostMapping("/api/admins/invitations")
    @ResponseStatus(HttpStatus.CREATED)
    public SendInvitationResponse create(@Valid @RequestBody CreateInvitationRequest req) {
        return invitationService.create(CurrentAdmin.get().id(), req);
    }

    @GetMapping("/api/admins/invitations")
    public List<InvitationDto> list() {
        return invitationService.listPending();
    }

    @PostMapping("/api/admins/invitations/{id}/resend")
    public SendInvitationResponse resend(@PathVariable Long id) {
        return invitationService.resend(id, CurrentAdmin.get().id());
    }

    @DeleteMapping("/api/admins/invitations/{id}")
    public ResponseEntity<Void> revoke(@PathVariable Long id) {
        invitationService.revoke(id);
        return ResponseEntity.noContent().build();
    }

    /* ----- Public : la personne invitée ouvre le lien reçu ----- */

    @GetMapping("/api/invitations/{token}")
    public PublicInvitationDto check(@PathVariable String token) {
        return invitationService.check(token);
    }

    @PostMapping("/api/invitations/accept")
    public LoginResponse accept(@Valid @RequestBody AcceptInvitationRequest req) {
        return invitationService.accept(req);
    }
}
