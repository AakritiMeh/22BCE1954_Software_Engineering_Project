package com.hackrx.BajajFinserv.Service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class GeminiConfig {

    @Value("${gemini.chunks.apiKey}")
    private String chunksApiKey;

    @Value("${gemini.questions.apiKey}")
    private String questionsApiKey;

    @Value("${gemini.baseUrl}")
    private String baseUrl;

    @Value("${gemini.model}")
    private String model;

    @Value("${gemini.embedModel}")
    private String embedModel;

    @Bean
    public GeminiClient geminiChunks() {
        return new GeminiClient(chunksApiKey, baseUrl, model, embedModel);
    }

    @Bean
    public GeminiClient geminiQuestions() {
        return new GeminiClient(questionsApiKey, baseUrl, model, embedModel);
    }
}

