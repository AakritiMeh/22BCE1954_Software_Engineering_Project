package com.hackrx.BajajFinserv.Service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import okhttp3.*;


import java.io.IOException;
import java.util.List;
import java.util.stream.Collectors;


public class GeminiClient {

    private final OkHttpClient http = new OkHttpClient();
    private final ObjectMapper mapper = new ObjectMapper();

    private final String apiKey;
    private final String baseUrl;
    private final String model;
    private final String embedModel;

    public GeminiClient(String apiKey, String baseUrl, String model, String embedModel) {
        this.apiKey = apiKey;
        this.baseUrl = baseUrl;
        this.model = model;
        this.embedModel = embedModel;
    }


    public double[] embed(String text) throws IOException {
        HttpUrl url = HttpUrl.parse(baseUrl + "/models/" + embedModel + ":embedContent")
                .newBuilder()
                .addQueryParameter("key", apiKey)
                .build();

        String bodyJson = """
                {
                  "content": { "parts": [{"text": %s}] }
                }
                """.formatted(mapper.writeValueAsString(text));

        Request req = new Request.Builder()
                .url(url)
                .post(RequestBody.create(bodyJson, MediaType.parse("application/json")))
                .build();

        try (Response res = http.newCall(req).execute()) {
            if (!res.isSuccessful()) {
                throw new IOException("Embed failed: " + res);
            }
            JsonNode root = mapper.readTree(res.body().string());
            JsonNode values;

            if (root.has("embedding")) {
                values = root.at("/embedding/values");
            } else {
                values = root.at("/embeddings/0/values");
            }

            double[] vec = new double[values.size()];
            for (int i = 0; i < values.size(); i++) {
                vec[i] = values.get(i).asDouble();
            }
            return vec;

        }
    }



public String answerWithContext(String question, List<String> topChunks) throws IOException {
    HttpUrl url = HttpUrl.parse(baseUrl + "/models/" + model + ":generateContent")
            .newBuilder()
            .addQueryParameter("key", apiKey)
            .build();

    String context = topChunks.stream()
            .map(c -> "chunk\n" + c + "\n")
            .collect(Collectors.joining("\n\n"));

    String prompt = """
        You are a precise policy Q&A assistant.
        Answer the user's question ONLY using the context chunks below.
        If the answer is not present, say "Not found in document."

        Context:
        %s

        Question: %s

        Return a short, direct answer.
        """.formatted(context, question);

    String bodyJson = """
        {
          "contents": [{
            "parts": [{"text": %s}]
          }]
        }
        """.formatted(mapper.writeValueAsString(prompt));

    Request req = new Request.Builder()
            .url(url)
            .post(RequestBody.create(bodyJson, MediaType.parse("application/json")))
            .build();

    try (Response res = http.newCall(req).execute()) {
        if (!res.isSuccessful()) {
            throw new IOException("Generate failed: " + res);
        }
        return mapper.readTree(res.body().string())
                .at("/candidates/0/content/parts/0/text")
                .asText("");
    }
}


}
