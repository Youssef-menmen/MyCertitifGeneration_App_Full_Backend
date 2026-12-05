package com.emsi.certgen.config;

import java.time.Duration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class AiConfig {

    /** Client HTTP dédié à l'API d'IA (délai de réponse jusqu'à 60 s). */
    @Bean
    public RestClient aiRestClient(RestClient.Builder builder, AiProperties props) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout((int) Duration.ofSeconds(10).toMillis());
        factory.setReadTimeout((int) Duration.ofSeconds(60).toMillis());
        return builder.baseUrl(props.effectiveBaseUrl()).requestFactory(factory).build();
    }
}
