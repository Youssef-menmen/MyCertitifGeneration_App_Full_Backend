package com.emsi.certgen.service;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import com.emsi.certgen.config.BrevoProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Envoi d'emails via l'API HTTPS de Brevo (POST /v3/smtp/email, en-tête "api-key").
 * Pas de SMTP : les ports SMTP sont bloqués sur les services gratuits de Render.
 * Plan gratuit Brevo : 300 emails par jour.
 */
@Component
public class BrevoClient {

    private static final Logger log = LoggerFactory.getLogger(BrevoClient.class);

    private final BrevoProperties props;
    private final RestClient rest;
    private final ObjectMapper objectMapper;

    public BrevoClient(BrevoProperties props, RestClient.Builder builder, ObjectMapper objectMapper) {
        this.props = props;
        this.objectMapper = objectMapper;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout((int) Duration.ofSeconds(10).toMillis());
        factory.setReadTimeout((int) Duration.ofSeconds(30).toMillis());
        this.rest = builder.baseUrl(props.effectiveBaseUrl()).requestFactory(factory).build();
    }

    public record Mail(String to, String toName, String subject, String text, String html) {}

    public record Result(boolean success, int statusCode, String error) {}

    public boolean isConfigured() {
        return props.isConfigured();
    }

    public Result send(Mail mail) {
        if (!props.isConfigured()) {
            return new Result(false, 0, "Brevo n'est pas configuré (BREVO_API_KEY et BREVO_FROM_EMAIL requis).");
        }
        try {
            ResponseEntity<String> response = rest.post()
                    .uri("/v3/smtp/email")
                    .header("api-key", props.apiKey().trim())
                    .accept(MediaType.APPLICATION_JSON)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(buildPayload(mail))
                    .retrieve()
                    .toEntity(String.class);
            return new Result(true, response.getStatusCode().value(), null);
        } catch (RestClientResponseException e) {
            String error = extractError(e.getResponseBodyAsString());
            log.warn("Brevo a refusé l'envoi vers {} : HTTP {} - {}", mail.to(), e.getStatusCode().value(), error);
            return new Result(false, e.getStatusCode().value(), "Brevo HTTP " + e.getStatusCode().value() + " : " + error);
        } catch (RestClientException e) {
            log.warn("Brevo injoignable : {}", e.getMessage());
            return new Result(false, 0, "Brevo injoignable : " + e.getMessage());
        }
    }

    Map<String, Object> buildPayload(Mail mail) {
        Map<String, Object> sender = new LinkedHashMap<>();
        sender.put("email", props.fromEmail().trim());
        if (props.fromName() != null && !props.fromName().isBlank()) {
            sender.put("name", props.fromName().trim());
        }
        Map<String, Object> to = new LinkedHashMap<>();
        to.put("email", mail.to().trim());
        if (mail.toName() != null && !mail.toName().isBlank()) {
            to.put("name", mail.toName().trim());
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("sender", sender);
        payload.put("to", List.of(to));
        payload.put("subject", mail.subject());
        payload.put("htmlContent", mail.html() == null || mail.html().isBlank() ? mail.text() : mail.html());
        if (mail.text() != null && !mail.text().isBlank()) {
            payload.put("textContent", mail.text());
        }
        return payload;
    }

    /** Erreurs Brevo : {"code":"unauthorized","message":"Key not found"}. */
    private String extractError(String body) {
        if (body == null || body.isBlank()) {
            return "réponse vide";
        }
        try {
            JsonNode node = objectMapper.readTree(body);
            String message = node.path("message").asText("");
            String code = node.path("code").asText("");
            if (!message.isBlank()) {
                return code.isBlank() ? message : message + " (" + code + ")";
            }
        } catch (Exception ignored) {
            // corps non JSON
        }
        return body.length() > 300 ? body.substring(0, 300) : body;
    }
}
