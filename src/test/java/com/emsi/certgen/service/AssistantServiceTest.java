package com.emsi.certgen.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.emsi.certgen.config.AiProperties;
import com.emsi.certgen.dto.AssistantDtos.ChatMessage;
import com.emsi.certgen.dto.AssistantDtos.ChatResponse;
import com.emsi.certgen.entity.Role;
import com.emsi.certgen.exception.ApiException;
import com.emsi.certgen.security.AuthenticatedAdmin;
import com.fasterxml.jackson.databind.ObjectMapper;

/** Assistant : appel au format OpenAI (Groq) simulé, sans réseau. */
class AssistantServiceTest {

    private MockRestServiceServer server;
    private AssistantService service;
    private final AuthenticatedAdmin admin = new AuthenticatedAdmin(7L, "sara", Role.ADMIN);

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.groq.test/openai/v1");
        server = MockRestServiceServer.bindTo(builder).build();
        AiProperties props = new AiProperties("https://api.groq.test/openai/v1", "gsk_test", "openai/gpt-oss-120b", 500, 2, "low");
        service = new AssistantService(props, builder.build(), new ObjectMapper());
    }

    private static final String OK = """
            {"choices":[{"message":{"role":"assistant","content":"<think>raisonnement</think>Cliquez sur **l'aperçu** pour placer le nom."}}]}
            """;

    @Test
    void sendsOpenAiCompatibleRequestWithGuideAndReturnsReply() {
        server.expect(requestTo("https://api.groq.test/openai/v1/chat/completions"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer gsk_test"))
                .andExpect(jsonPath("$.model").value("openai/gpt-oss-120b"))
                .andExpect(jsonPath("$.messages[0].role").value("system"))
                .andExpect(jsonPath("$.messages[1].content").value("Comment placer le nom ?"))
                .andExpect(jsonPath("$.max_tokens").value(500))
                .andExpect(jsonPath("$.reasoning_effort").value("low"))
                .andRespond(withSuccess(OK, MediaType.APPLICATION_JSON));

        ChatResponse r = service.chat(admin, List.of(new ChatMessage("user", "Comment placer le nom ?")));
        assertThat(r.reply()).isEqualTo("Cliquez sur **l'aperçu** pour placer le nom.");
        assertThat(r.remainingToday()).isEqualTo(1);
        server.verify();
    }

    @Test
    void systemPromptContainsGuideAndRole() {
        String prompt = service.systemPrompt(admin);
        assertThat(prompt).contains("Guide utilisateur").contains("n'a PAS accès au Dashboard");
        assertThat(service.systemPrompt(new AuthenticatedAdmin(1L, "boss", Role.SUPER_ADMIN))).contains("SUPER ADMIN");
    }

    @Test
    void dailyLimitPerAdmin() {
        server.expect(requestTo("https://api.groq.test/openai/v1/chat/completions")).andRespond(withSuccess(OK, MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://api.groq.test/openai/v1/chat/completions")).andRespond(withSuccess(OK, MediaType.APPLICATION_JSON));
        List<ChatMessage> q = List.of(new ChatMessage("user", "Question"));
        service.chat(admin, q);
        service.chat(admin, q);
        ApiException ex = catchThrowableOfType(() -> service.chat(admin, q), ApiException.class);
        assertThat(ex).isNotNull();
        assertThat(ex.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(ex.getMessage()).contains("épuisé pour aujourd'hui").doesNotContain("2");
    }

    @Test
    void providerDailyQuotaBlocksUntilTomorrow() {
        String body = "{\"error\":{\"message\":\"Rate limit reached for model on tokens per day (TPD): Limit 200000\"}}";
        server.expect(requestTo("https://api.groq.test/openai/v1/chat/completions"))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).contentType(MediaType.APPLICATION_JSON).body(body));
        assertThatThrownBy(() -> service.chat(admin, List.of(new ChatMessage("user", "Q"))))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("disponible demain");
        // Quota épuisé pour tout le monde : plus d'appel au fournisseur aujourd'hui.
        AuthenticatedAdmin other = new AuthenticatedAdmin(8L, "nadia", Role.ADMIN);
        assertThat(service.status(other).remainingToday()).isZero();
        assertThatThrownBy(() -> service.chat(other, List.of(new ChatMessage("user", "Q"))))
                .hasMessageContaining("disponible demain");
        server.verify();
    }

    @Test
    void systemPromptAllowsFrenchEnglishArabic() {
        assertThat(service.systemPrompt(admin)).contains("français, anglais ou arabe");
    }

    @Test
    void providerRateLimitIsTranslated() {
        server.expect(requestTo("https://api.groq.test/openai/v1/chat/completions")).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        assertThatThrownBy(() -> service.chat(admin, List.of(new ChatMessage("user", "Q"))))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Réessayez dans une minute");
    }

    @Test
    void invalidKeyIsTranslated() {
        server.expect(requestTo("https://api.groq.test/openai/v1/chat/completions")).andRespond(withStatus(HttpStatus.UNAUTHORIZED));
        assertThatThrownBy(() -> service.chat(admin, List.of(new ChatMessage("user", "Q"))))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("AI_API_KEY");
    }

    @Test
    void lastMessageMustBeAQuestion() {
        assertThatThrownBy(() -> service.chat(admin, List.of(new ChatMessage("assistant", "Bonjour"))))
                .isInstanceOf(ApiException.class);
    }
}
