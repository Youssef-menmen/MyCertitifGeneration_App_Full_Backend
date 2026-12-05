package com.emsi.certgen.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.emsi.certgen.dto.AssistantDtos.ChatRequest;
import com.emsi.certgen.dto.AssistantDtos.ChatResponse;
import com.emsi.certgen.dto.AssistantDtos.StatusResponse;
import com.emsi.certgen.security.CurrentAdmin;
import com.emsi.certgen.service.AssistantService;

import jakarta.validation.Valid;

/** Assistant d'aide (tout admin connecté). */
@RestController
@RequestMapping("/api/assistant")
public class AssistantController {

    private final AssistantService assistantService;

    public AssistantController(AssistantService assistantService) {
        this.assistantService = assistantService;
    }

    @GetMapping("/status")
    public StatusResponse status() {
        return assistantService.status(CurrentAdmin.get());
    }

    @PostMapping("/chat")
    public ChatResponse chat(@Valid @RequestBody ChatRequest req) {
        return assistantService.chat(CurrentAdmin.get(), req.messages());
    }
}
