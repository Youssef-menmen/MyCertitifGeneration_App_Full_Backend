package com.emsi.certgen.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import com.emsi.certgen.config.AiProperties;
import com.emsi.certgen.dto.AssistantDtos.ChatMessage;
import com.emsi.certgen.dto.AssistantDtos.ChatResponse;
import com.emsi.certgen.dto.AssistantDtos.StatusResponse;
import com.emsi.certgen.exception.ApiException;
import com.emsi.certgen.security.AuthenticatedAdmin;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Assistant d'aide : répond aux questions sur l'utilisation de l'application à partir du
 * guide utilisateur (resources/assistant/guide-utilisateur.md). Aucune donnée d'étudiant
 * n'est envoyée au fournisseur d'IA. Limite de questions par admin et par jour.
 */
@Service
public class AssistantService {

    private static final Logger log = LoggerFactory.getLogger(AssistantService.class);
    /** Messages précédents conservés pour le contexte (le reste est ignoré). */
    private static final int HISTORY = 8;
    private static final int MAX_CHARS = 2000;

    private final AiProperties props;
    private final RestClient rest;
    private final ObjectMapper objectMapper;
    private final String guide;
    private final Map<String, Integer> usage = new ConcurrentHashMap<>();
    /** Jour (UTC) où le quota quotidien du fournisseur d'IA a été épuisé, pour tous les admins. */
    private volatile LocalDate providerExhaustedOn;

    /** Message affiché quand le quota du jour est épuisé (limite par admin ou quota du fournisseur). */
    static final String QUOTA_MESSAGE = "Le quota de questions de l'assistant est épuisé pour aujourd'hui. "
            + "Il sera de nouveau disponible demain. Merci de votre compréhension.";

    public AssistantService(AiProperties props, @Qualifier("aiRestClient") RestClient rest, ObjectMapper objectMapper) {
        this.props = props;
        this.rest = rest;
        this.objectMapper = objectMapper;
        this.guide = loadGuide();
    }

    private static String loadGuide() {
        try (InputStream in = new ClassPathResource("assistant/guide-utilisateur.md").getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            log.warn("Guide utilisateur de l'assistant introuvable : {}", e.getMessage());
            return "";
        }
    }

    private static String usageKey(Long adminId) {
        return adminId + ":" + LocalDate.now(ZoneOffset.UTC);
    }

    private static LocalDate today() {
        return LocalDate.now(ZoneOffset.UTC);
    }

    private int remaining(Long adminId) {
        if (today().equals(providerExhaustedOn)) {
            return 0;
        }
        return Math.max(0, props.effectiveDailyLimit() - usage.getOrDefault(usageKey(adminId), 0));
    }

    public StatusResponse status(AuthenticatedAdmin admin) {
        return new StatusResponse(props.isConfigured(), props.effectiveDailyLimit(), remaining(admin.id()));
    }

    String systemPrompt(AuthenticatedAdmin admin) {
        String role = admin.isSuperAdmin()
                ? "L'utilisateur est SUPER ADMIN : il a accès au Dashboard et à la gestion des admins (Admins, invitations)."
                : "L'utilisateur est ADMIN (pas super admin) : il n'a PAS accès au Dashboard ni à la gestion des admins ; "
                        + "s'il en a besoin, il doit s'adresser au super administrateur.";
        return """
                Tu es l'assistant d'aide du « Générateur de certificats EMSI ».
                Règles :
                - Réponds dans la langue de la question : français, anglais ou arabe (arabe standard). Pour toute autre langue, réponds en français.
                - Garde les noms des boutons et des menus tels qu'ils apparaissent dans l'application (en français, entre guillemets), même si tu réponds en anglais ou en arabe.
                - Sois clair et concis (quelques phrases ou une courte liste d'étapes).
                - Réponds UNIQUEMENT sur l'utilisation de cette application, à partir du guide ci-dessous.
                - Si la réponse n'est pas dans le guide, dis-le honnêtement et conseille de contacter le super administrateur. N'invente aucune fonctionnalité.
                - Ne demande jamais de mot de passe ni de données personnelles.
                - Pour une question sans rapport avec l'application, réponds poliment que tu es limité à l'aide sur le générateur de certificats.
                - Utilise le Markdown simple seulement : **gras**, listes avec « - » ou « 1. », `code`.
                %s

                ===== GUIDE UTILISATEUR =====
                %s
                """.formatted(role, guide);
    }

    public ChatResponse chat(AuthenticatedAdmin admin, List<ChatMessage> messages) {
        if (!props.isConfigured()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "L'assistant n'est pas configuré (variable AI_API_KEY manquante).");
        }
        if (!"user".equals(messages.get(messages.size() - 1).role())) {
            throw ApiException.badRequest("Le dernier message doit être votre question.");
        }
        if (remaining(admin.id()) <= 0) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, QUOTA_MESSAGE);
        }

        String reply = callProvider(buildPayload(admin, messages));
        int used = usage.merge(usageKey(admin.id()), 1, Integer::sum);
        return new ChatResponse(reply, Math.max(0, props.effectiveDailyLimit() - used));
    }

    Map<String, Object> buildPayload(AuthenticatedAdmin admin, List<ChatMessage> messages) {
        List<Map<String, String>> list = new ArrayList<>();
        list.add(Map.of("role", "system", "content", systemPrompt(admin)));
        int from = Math.max(0, messages.size() - HISTORY);
        for (ChatMessage m : messages.subList(from, messages.size())) {
            String content = m.content().trim();
            list.add(Map.of("role", m.role(), "content", content.length() > MAX_CHARS ? content.substring(0, MAX_CHARS) : content));
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("model", props.effectiveModel());
        payload.put("messages", list);
        payload.put("temperature", 0.3);
        payload.put("max_tokens", props.effectiveMaxTokens());
        // Option propre à certains modèles (gpt-oss sur Groq) : laisser vide pour un autre fournisseur.
        if (props.reasoningEffort() != null && !props.reasoningEffort().isBlank()) {
            payload.put("reasoning_effort", props.reasoningEffort().trim());
        }
        return payload;
    }

    private String callProvider(Map<String, Object> payload) {
        String body;
        try {
            body = rest.post()
                    .uri("/chat/completions")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + props.apiKey().trim())
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(String.class);
        } catch (RestClientResponseException e) {
            int status = e.getStatusCode().value();
            log.warn("Fournisseur d'IA : HTTP {} - {}", status, abbreviate(e.getResponseBodyAsString()));
            if (status == 429) {
                if (isDailyQuota(e.getResponseBodyAsString())) {
                    providerExhaustedOn = today();
                    throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, QUOTA_MESSAGE);
                }
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,
                        "L'assistant est très sollicité en ce moment. Réessayez dans une minute.");
            }
            if (status == 401 || status == 403) {
                throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                        "La clé de l'assistant est invalide ou expirée (AI_API_KEY).");
            }
            throw new ApiException(HttpStatus.BAD_GATEWAY,
                    "L'assistant n'a pas pu répondre (erreur " + status + " du fournisseur d'IA).");
        } catch (RestClientException e) {
            log.warn("Fournisseur d'IA injoignable : {}", e.getMessage());
            throw new ApiException(HttpStatus.BAD_GATEWAY, "L'assistant est momentanément injoignable. Réessayez.");
        }
        return extractReply(body);
    }

    String extractReply(String body) {
        try {
            JsonNode content = objectMapper.readTree(body).path("choices").path(0).path("message").path("content");
            String text = content.isTextual() ? content.asText() : "";
            // Certains modèles renvoient leur raisonnement entre balises <think> : on le retire.
            text = text.replaceAll("(?s)<think>.*?</think>", "").trim();
            if (text.isEmpty()) {
                throw new ApiException(HttpStatus.BAD_GATEWAY, "L'assistant a renvoyé une réponse vide. Reformulez votre question.");
            }
            return text;
        } catch (IOException e) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Réponse illisible du fournisseur d'IA.");
        }
    }

    /** Groq précise la limite atteinte : « per day (TPD) » / « (RPD) » = quota du jour épuisé. */
    static boolean isDailyQuota(String body) {
        if (body == null) {
            return false;
        }
        String b = body.toLowerCase();
        return b.contains("per day") || b.contains("(tpd)") || b.contains("(rpd)");
    }

    private static String abbreviate(String s) {
        if (s == null) {
            return "";
        }
        return s.length() > 300 ? s.substring(0, 300) : s;
    }
}
