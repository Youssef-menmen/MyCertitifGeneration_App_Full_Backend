package com.emsi.certgen.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Assistant d'aide (préfixe "ai"). Toute API compatible OpenAI convient :
 * Groq par défaut, Gemini ou Mistral en changeant base-url, api-key et model.
 */
@ConfigurationProperties(prefix = "ai")
public record AiProperties(String baseUrl, String apiKey, String model, int maxTokens, int dailyLimit,
                           String reasoningEffort) {

    public boolean isConfigured() {
        return apiKey != null && !apiKey.isBlank();
    }

    public String effectiveBaseUrl() {
        String url = baseUrl == null || baseUrl.isBlank() ? "https://api.groq.com/openai/v1" : baseUrl.trim();
        while (url.endsWith("/")) {
            url = url.substring(0, url.length() - 1);
        }
        return url;
    }

    public String effectiveModel() {
        return model == null || model.isBlank() ? "openai/gpt-oss-120b" : model.trim();
    }

    public int effectiveMaxTokens() {
        return maxTokens > 0 ? maxTokens : 800;
    }

    /** Nombre de questions par admin et par jour (0 ou négatif = 30). */
    public int effectiveDailyLimit() {
        return dailyLimit > 0 ? dailyLimit : 30;
    }
}
