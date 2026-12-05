package com.emsi.certgen.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import com.emsi.certgen.config.BrevoProperties;
import com.fasterxml.jackson.databind.ObjectMapper;

class BrevoClientTest {

    private BrevoClient client(String apiKey) {
        BrevoProperties props = new BrevoProperties(apiKey, "noreply@emsi.ma", "EMSI", null);
        return new BrevoClient(props, RestClient.builder(), new ObjectMapper());
    }

    private static BrevoClient.Mail mail() {
        return new BrevoClient.Mail("sara@x.ma", "Sara Admin", "Objet", "Texte", "<p>HTML</p>");
    }

    @Test
    @SuppressWarnings("unchecked")
    void buildsBrevoPayload() {
        Map<String, Object> payload = client("xkeysib-test").buildPayload(mail());
        assertThat(((Map<String, Object>) payload.get("sender")).get("email")).isEqualTo("noreply@emsi.ma");
        assertThat(((Map<String, Object>) payload.get("sender")).get("name")).isEqualTo("EMSI");
        Map<String, Object> to = ((List<Map<String, Object>>) payload.get("to")).get(0);
        assertThat(to).containsEntry("email", "sara@x.ma").containsEntry("name", "Sara Admin");
        assertThat(payload).containsEntry("subject", "Objet")
                .containsEntry("htmlContent", "<p>HTML</p>")
                .containsEntry("textContent", "Texte");
    }

    @Test
    void notConfiguredReturnsClearError() {
        BrevoClient.Result result = client("").send(mail());
        assertThat(result.success()).isFalse();
        assertThat(result.error()).contains("BREVO_API_KEY");
    }
}
