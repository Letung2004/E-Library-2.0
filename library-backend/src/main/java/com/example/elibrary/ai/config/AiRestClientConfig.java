package com.example.elibrary.ai.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

@Configuration
public class AiRestClientConfig {

    private static final String DEFAULT_GEMINI_BASE_URL = "https://generativelanguage.googleapis.com/v1beta";

    @Bean(name = "geminiRestClient")
    public RestClient geminiRestClient(GeminiProperties properties) {
        GeminiProperties.Gemini gemini = properties.getGemini();

        int connectMs = Math.max(1000, gemini.getConnectTimeoutMs());
        int readMs = Math.max(1000, gemini.getReadTimeoutMs());

        HttpClient jdkHttpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(connectMs))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();

        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(jdkHttpClient);
        requestFactory.setReadTimeout(Duration.ofMillis(readMs));

        String rawBaseUrl = StringUtils.hasText(gemini.getBaseUrl())
                ? gemini.getBaseUrl().trim()
                : DEFAULT_GEMINI_BASE_URL;
        String normalizedBaseUrl = rawBaseUrl.replaceAll("/+$", "");

        return RestClient.builder()
                .baseUrl(normalizedBaseUrl)
                .requestFactory(requestFactory)
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .build();
    }
}
