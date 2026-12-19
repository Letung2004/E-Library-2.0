package com.example.elibrary.ai.config;

import lombok.Data;
import lombok.ToString;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "ai")
@Data
public class GeminiProperties {

    private Gemini gemini = new Gemini();
    private Rag rag = new Rag();

    @Data
    public static class Gemini {
        @ToString.Exclude
        private String apiKey = "";
        private String baseUrl = "https://generativelanguage.googleapis.com/v1beta";
        private String chatModel = "gemini-flash-lite-latest";
        private String embeddingModel = "gemini-embedding-001";
        private int embeddingDimensions = 768;
        private int connectTimeoutMs = 15000;
        private int readTimeoutMs = 120000;
    }

    @Data
    public static class Rag {
        private String vectorStoreDir = "vector-store";
        private int chunkSize = 1000;
        private int chunkOverlap = 200;
        private int defaultTopK = 5;
        private double minSimilarityScore = 0.25;
        private int embedBatchSize = 50;
    }
}
