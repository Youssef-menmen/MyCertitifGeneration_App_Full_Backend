package com.emsi.certgen.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AssistantDtos {

    private AssistantDtos() {}

    public record ChatMessage(
            @NotBlank @Pattern(regexp = "user|assistant", message = "Rôle de message invalide") String role,
            @NotBlank(message = "Message vide") @Size(max = 4000, message = "Message trop long (4 000 caractères maximum)")
            String content) {}

    public record ChatRequest(
            @NotEmpty(message = "Aucune question") @Size(max = 30, message = "Conversation trop longue : commencez-en une nouvelle")
            List<@Valid ChatMessage> messages) {}

    public record ChatResponse(String reply, int remainingToday) {}

    public record StatusResponse(boolean enabled, int dailyLimit, int remainingToday) {}
}
