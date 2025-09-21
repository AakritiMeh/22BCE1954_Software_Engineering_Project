//
//package com.hackrx.BajajFinserv.Service;
//
//import com.fasterxml.jackson.databind.JsonNode;
//import com.fasterxml.jackson.databind.ObjectMapper;
//import com.fasterxml.jackson.databind.node.ArrayNode;
//import com.fasterxml.jackson.databind.node.ObjectNode;
//import lombok.extern.slf4j.Slf4j;
//import okhttp3.*;
//        import org.springframework.beans.factory.annotation.Value;
//import org.springframework.stereotype.Service;
//
//import java.io.IOException;
//import java.security.MessageDigest;
//import java.security.NoSuchAlgorithmException;
//import java.util.ArrayList;
//import java.util.List;
//
//@Slf4j
//@Service
//public class PineconeClient {
//
//    private final OkHttpClient http = new OkHttpClient();
//    private final ObjectMapper mapper = new ObjectMapper();
//
//    @Value("${pinecone.apiKey}")
//    private String apiKey;
//
//    @Value("${pinecone.environment}")
//    private String environment;
//
//    @Value("${pinecone.indexName}")
//    private String indexName;
//
//    @Value("${pinecone.baseUrl}")
//    private String baseUrl;
//
//    public static class SearchResult {
//        private final String id;
//        private final String text;
//        private final float score;
//
//        public SearchResult(String id, String text, float score) {
//            this.id = id;
//            this.text = text;
//            this.score = score;
//        }
//
//        public String getId() { return id; }
//        public String getText() { return text; }
//        public float getScore() { return score; }
//    }
//
//    /**
//     * Store chunks with their embeddings in Pinecone
//     */
//    public void storeChunks(List<String> chunks, List<double[]> embeddings, String documentId) throws IOException {
//        if (chunks.size() != embeddings.size()) {
//            throw new IllegalArgumentException("Chunks and embeddings lists must have the same size");
//        }
//
//        String indexUrl ="https://" + indexHost + "/vectors/upsert";
//
//        ObjectNode requestBody = mapper.createObjectNode();
//        ArrayNode vectors = mapper.createArrayNode();
//
//        for (int i = 0; i < chunks.size(); i++) {
//            String chunkId = generateChunkId(documentId, i, chunks.get(i));
//
//            ObjectNode vector = mapper.createObjectNode();
//            vector.put("id", chunkId);
//
//            ArrayNode values = mapper.createArrayNode();
//            for (double value : embeddings.get(i)) {
//                values.add(value);
//            }
//            vector.set("values", values);
//
//            // Store metadata including the original text
//            ObjectNode metadata = mapper.createObjectNode();
//            metadata.put("text", chunks.get(i));
//            metadata.put("document_id", documentId);
//            metadata.put("chunk_index", i);
//            vector.set("metadata", metadata);
//
//            vectors.add(vector);
//        }
//
//        requestBody.set("vectors", vectors);
//
//        Request request = new Request.Builder()
//                .url(indexUrl)
//                .addHeader("Api-Key", apiKey)
//                .addHeader("Content-Type", "application/json")
//                .post(RequestBody.create(requestBody.toString(), MediaType.parse("application/json")))
//                .build();
//
//        try (Response response = http.newCall(request).execute()) {
//            if (!response.isSuccessful()) {
//                String errorBody = response.body() != null ? response.body().string() : "Unknown error";
//                throw new IOException("Failed to store chunks in Pinecone: " + response.code() + " - " + errorBody);
//            }
//            log.info("Successfully stored {} chunks for document {}", chunks.size(), documentId);
//        }
//    }
//
//    /**
//     * Search for similar chunks using query embedding
//     */
//    public List<SearchResult> searchSimilarChunks(double[] queryEmbedding, int topK) throws IOException {
//        String indexUrl = String.format("https://%s-%s.svc.%s.pinecone.io/query",
//                indexName, environment, environment);
//
//        ObjectNode requestBody = mapper.createObjectNode();
//        requestBody.put("topK", topK);
//        requestBody.put("includeMetadata", true);
//        requestBody.put("includeValues", false);
//
//        ArrayNode vector = mapper.createArrayNode();
//        for (double value : queryEmbedding) {
//            vector.add(value);
//        }
//        requestBody.set("vector", vector);
//
//        Request request = new Request.Builder()
//                .url(indexUrl)
//                .addHeader("Api-Key", apiKey)
//                .addHeader("Content-Type", "application/json")
//                .post(RequestBody.create(requestBody.toString(), MediaType.parse("application/json")))
//                .build();
//
//        try (Response response = http.newCall(request).execute()) {
//            if (!response.isSuccessful()) {
//                String errorBody = response.body() != null ? response.body().string() : "Unknown error";
//                throw new IOException("Failed to search Pinecone: " + response.code() + " - " + errorBody);
//            }
//
//            JsonNode responseBody = mapper.readTree(response.body().string());
//            JsonNode matches = responseBody.get("matches");
//
//            List<SearchResult> results = new ArrayList<>();
//            if (matches != null && matches.isArray()) {
//                for (JsonNode match : matches) {
//                    String id = match.get("id").asText();
//                    float score = match.get("score").floatValue();
//                    JsonNode metadata = match.get("metadata");
//                    String text = metadata != null ? metadata.get("text").asText("") : "";
//
//                    results.add(new SearchResult(id, text, score));
//                }
//            }
//
//            log.info("Found {} similar chunks", results.size());
//            return results;
//        }
//    }
//
//    /**
//     * Check if document chunks already exist in Pinecone
//     */
//    public boolean documentExists(String documentId) throws IOException {
//        // Try to fetch vectors with the document_id metadata
//        String indexUrl = String.format("https://%s-%s.svc.%s.pinecone.io/query",
//                indexName, environment, environment);
//
//        ObjectNode requestBody = mapper.createObjectNode();
//        requestBody.put("topK", 1);
//        requestBody.put("includeMetadata", true);
//        requestBody.put("includeValues", false);
//
//        // Create a dummy vector for querying (we just want to check metadata)
//        ArrayNode dummyVector = mapper.createArrayNode();
//        for (int i = 0; i < 768; i++) { // Assuming 768-dimensional embeddings, adjust as needed
//            dummyVector.add(0.0);
//        }
//        requestBody.set("vector", dummyVector);
//
//        // Filter by document_id
//        ObjectNode filter = mapper.createObjectNode();
//        filter.put("document_id", documentId);
//        requestBody.set("filter", filter);
//
//        Request request = new Request.Builder()
//                .url(indexUrl)
//                .addHeader("Api-Key", apiKey)
//                .addHeader("Content-Type", "application/json")
//                .post(RequestBody.create(requestBody.toString(), MediaType.parse("application/json")))
//                .build();
//
//        try (Response response = http.newCall(request).execute()) {
//            if (!response.isSuccessful()) {
//                log.warn("Failed to check document existence: {}", response.code());
//                return false;
//            }
//
//            JsonNode responseBody = mapper.readTree(response.body().string());
//            JsonNode matches = responseBody.get("matches");
//
//            return matches != null && matches.isArray() && matches.size() > 0;
//        }
//    }
//
//    /**
//     * Delete vectors for a specific document
//     */
//    public void deleteDocument(String documentId) throws IOException {
//        String indexUrl = String.format("https://%s-%s.svc.%s.pinecone.io/vectors/delete",
//                indexName, environment, environment);
//
//        ObjectNode requestBody = mapper.createObjectNode();
//        ObjectNode filter = mapper.createObjectNode();
//        filter.put("document_id", documentId);
//        requestBody.set("filter", filter);
//
//        Request request = new Request.Builder()
//                .url(indexUrl)
//                .addHeader("Api-Key", apiKey)
//                .addHeader("Content-Type", "application/json")
//                .post(RequestBody.create(requestBody.toString(), MediaType.parse("application/json")))
//                .build();
//
//        try (Response response = http.newCall(request).execute()) {
//            if (!response.isSuccessful()) {
//                String errorBody = response.body() != null ? response.body().string() : "Unknown error";
//                throw new IOException("Failed to delete document from Pinecone: " + response.code() + " - " + errorBody);
//            }
//            log.info("Successfully deleted document {} from Pinecone", documentId);
//        }
//    }
//
//    /**
//     * Generate a unique chunk ID based on document ID, chunk index, and content hash
//     */
//    private String generateChunkId(String documentId, int chunkIndex, String chunkContent) {
//        try {
//            MessageDigest digest = MessageDigest.getInstance("MD5");
//            String input = documentId + "_" + chunkIndex + "_" + chunkContent;
//            byte[] hash = digest.digest(input.getBytes());
//            StringBuilder hexString = new StringBuilder();
//
//            for (byte b : hash) {
//                String hex = Integer.toHexString(0xff & b);
//                if (hex.length() == 1) {
//                    hexString.append('0');
//                }
//                hexString.append(hex);
//            }
//
//            return documentId + "_" + chunkIndex + "_" + hexString.toString().substring(0, 8);
//        } catch (NoSuchAlgorithmException e) {
//            // Fallback to simple concatenation
//            return documentId + "_" + chunkIndex + "_" + Math.abs(chunkContent.hashCode());
//        }
//    }
//}

//package com.hackrx.BajajFinserv.Service;
//
//import com.fasterxml.jackson.databind.JsonNode;
//import com.fasterxml.jackson.databind.ObjectMapper;
//import com.fasterxml.jackson.databind.node.ArrayNode;
//import com.fasterxml.jackson.databind.node.ObjectNode;
//import lombok.extern.slf4j.Slf4j;
//import okhttp3.*;
//import org.springframework.beans.factory.annotation.Value;
//import org.springframework.stereotype.Service;
//
//import java.io.IOException;
//import java.security.MessageDigest;
//import java.security.NoSuchAlgorithmException;
//import java.util.ArrayList;
//import java.util.List;
//
//@Slf4j
//@Service
//public class PineconeClient {
//
//    private final OkHttpClient http = new OkHttpClient();
//    private final ObjectMapper mapper = new ObjectMapper();
//
//    @Value("${pinecone.apiKey}")
//    private String apiKey;
//
//    @Value("${pinecone.indexHost}")
//    private String indexHost;
//
//    public static class SearchResult {
//        private final String id;
//        private final String text;
//        private final float score;
//
//        public SearchResult(String id, String text, float score) {
//            this.id = id;
//            this.text = text;
//            this.score = score;
//        }
//
//        public String getId() { return id; }
//        public String getText() { return text; }
//        public float getScore() { return score; }
//    }
//
//    /**
//     * Store chunks with their embeddings in Pinecone
//     */
//    public void storeChunks(List<String> chunks, List<double[]> embeddings, String documentId) throws IOException {
//        if (chunks.size() != embeddings.size()) {
//            throw new IllegalArgumentException("Chunks and embeddings lists must have the same size");
//        }
//
//        String indexUrl = "https://" + indexHost + "/vectors/upsert";
//        log.info("Attempting to store chunks at URL: {}", indexUrl);
//
//        ObjectNode requestBody = mapper.createObjectNode();
//        ArrayNode vectors = mapper.createArrayNode();
//
//        for (int i = 0; i < chunks.size(); i++) {
//            String chunkId = generateChunkId(documentId, i, chunks.get(i));
//
//            ObjectNode vector = mapper.createObjectNode();
//            vector.put("id", chunkId);
//
//            ArrayNode values = mapper.createArrayNode();
//            for (double value : embeddings.get(i)) {
//                values.add(value);
//            }
//            vector.set("values", values);
//
//            // Store metadata including the original text
//            ObjectNode metadata = mapper.createObjectNode();
//            metadata.put("text", chunks.get(i));
//            metadata.put("document_id", documentId);
//            metadata.put("chunk_index", i);
//            vector.set("metadata", metadata);
//
//            vectors.add(vector);
//        }
//
//        requestBody.set("vectors", vectors);
//
//        Request request = new Request.Builder()
//                .url(indexUrl)
//                .addHeader("Api-Key", apiKey)
//                .addHeader("Content-Type", "application/json")
//                .post(RequestBody.create(requestBody.toString(), MediaType.parse("application/json")))
//                .build();
//
//        try (Response response = http.newCall(request).execute()) {
//            if (!response.isSuccessful()) {
//                String errorBody = response.body() != null ? response.body().string() : "Unknown error";
//                log.error("Pinecone API Error - Status: {}, Body: {}", response.code(), errorBody);
//                throw new IOException("Failed to store chunks in Pinecone: " + response.code() + " - " + errorBody);
//            }
//            log.info("Successfully stored {} chunks for document {}", chunks.size(), documentId);
//        }
//    }
//
//    /**
//     * Search for similar chunks using query embedding
//     */
//    public List<SearchResult> searchSimilarChunks(double[] queryEmbedding, int topK) throws IOException {
//        String indexUrl = "https://" + indexHost + "/query";
//
//        ObjectNode requestBody = mapper.createObjectNode();
//        requestBody.put("topK", topK);
//        requestBody.put("includeMetadata", true);
//        requestBody.put("includeValues", false);
//
//        ArrayNode vector = mapper.createArrayNode();
//        for (double value : queryEmbedding) {
//            vector.add(value);
//        }
//        requestBody.set("vector", vector);
//
//        Request request = new Request.Builder()
//                .url(indexUrl)
//                .addHeader("Api-Key", apiKey)
//                .addHeader("Content-Type", "application/json")
//                .post(RequestBody.create(requestBody.toString(), MediaType.parse("application/json")))
//                .build();
//
//        try (Response response = http.newCall(request).execute()) {
//            if (!response.isSuccessful()) {
//                String errorBody = response.body() != null ? response.body().string() : "Unknown error";
//                throw new IOException("Failed to search Pinecone: " + response.code() + " - " + errorBody);
//            }
//
//            JsonNode responseBody = mapper.readTree(response.body().string());
//            JsonNode matches = responseBody.get("matches");
//
//            List<SearchResult> results = new ArrayList<>();
//            if (matches != null && matches.isArray()) {
//                for (JsonNode match : matches) {
//                    String id = match.get("id").asText();
//                    float score = match.get("score").floatValue();
//                    JsonNode metadata = match.get("metadata");
//                    String text = metadata != null ? metadata.get("text").asText("") : "";
//
//                    results.add(new SearchResult(id, text, score));
//                }
//            }
//
//            log.info("Found {} similar chunks", results.size());
//            return results;
//        }
//    }
//
//    /**
//     * Check if document chunks already exist in Pinecone
//     */
//    public boolean documentExists(String documentId) throws IOException {
//        String indexUrl = "https://" + indexHost + "/query";
//
//        ObjectNode requestBody = mapper.createObjectNode();
//        requestBody.put("topK", 1);
//        requestBody.put("includeMetadata", true);
//        requestBody.put("includeValues", false);
//
//        // Create a dummy vector for querying (we just want to check metadata)
//        ArrayNode dummyVector = mapper.createArrayNode();
//        for (int i = 0; i < 768; i++) { // Assuming 768-dimensional embeddings
//            dummyVector.add(0.0);
//        }
//        requestBody.set("vector", dummyVector);
//
//        // Filter by document_id
//        ObjectNode filter = mapper.createObjectNode();
//        filter.put("document_id", documentId);
//        requestBody.set("filter", filter);
//
//        Request request = new Request.Builder()
//                .url(indexUrl)
//                .addHeader("Api-Key", apiKey)
//                .addHeader("Content-Type", "application/json")
//                .post(RequestBody.create(requestBody.toString(), MediaType.parse("application/json")))
//                .build();
//
//        try (Response response = http.newCall(request).execute()) {
//            if (!response.isSuccessful()) {
//                log.warn("Failed to check document existence: {}", response.code());
//                return false;
//            }
//
//            JsonNode responseBody = mapper.readTree(response.body().string());
//            JsonNode matches = responseBody.get("matches");
//
//            return matches != null && matches.isArray() && matches.size() > 0;
//        }
//    }
//
//    /**
//     * Delete vectors for a specific document
//     */
//    public void deleteDocument(String documentId) throws IOException {
//        String indexUrl = "https://" + indexHost + "/vectors/delete";
//
//        ObjectNode requestBody = mapper.createObjectNode();
//        ObjectNode filter = mapper.createObjectNode();
//        filter.put("document_id", documentId);
//        requestBody.set("filter", filter);
//
//        Request request = new Request.Builder()
//                .url(indexUrl)
//                .addHeader("Api-Key", apiKey)
//                .addHeader("Content-Type", "application/json")
//                .post(RequestBody.create(requestBody.toString(), MediaType.parse("application/json")))
//                .build();
//
//        try (Response response = http.newCall(request).execute()) {
//            if (!response.isSuccessful()) {
//                String errorBody = response.body() != null ? response.body().string() : "Unknown error";
//                throw new IOException("Failed to delete document from Pinecone: " + response.code() + " - " + errorBody);
//            }
//            log.info("Successfully deleted document {} from Pinecone", documentId);
//        }
//    }
//
//    /**
//     * Generate a unique chunk ID based on document ID, chunk index, and content hash
//     */
//    private String generateChunkId(String documentId, int chunkIndex, String chunkContent) {
//        try {
//            MessageDigest digest = MessageDigest.getInstance("MD5");
//            String input = documentId + "_" + chunkIndex + "_" + chunkContent;
//            byte[] hash = digest.digest(input.getBytes());
//            StringBuilder hexString = new StringBuilder();
//
//            for (byte b : hash) {
//                String hex = Integer.toHexString(0xff & b);
//                if (hex.length() == 1) {
//                    hexString.append('0');
//                }
//                hexString.append(hex);
//            }
//
//            return documentId + "_" + chunkIndex + "_" + hexString.toString().substring(0, 8);
//        } catch (NoSuchAlgorithmException e) {
//            // Fallback to simple concatenation
//            return documentId + "_" + chunkIndex + "_" + Math.abs(chunkContent.hashCode());
//        }
//    }
//}

package com.hackrx.BajajFinserv.Service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.extern.slf4j.Slf4j;
import okhttp3.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
public class PineconeClient {

    private final OkHttpClient http;
    private final ObjectMapper mapper = new ObjectMapper();

    @Value("${pinecone.apiKey}")
    private String apiKey;

    @Value("${pinecone.indexHost}")
    private String indexHost;

    public PineconeClient() {
        // Configure OkHttpClient with longer timeouts
        this.http = new OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(60, TimeUnit.SECONDS)  // Increased for large uploads
                .readTimeout(60, TimeUnit.SECONDS)   // Increased for large responses
                .build();
    }

    public static class SearchResult {
        private final String id;
        private final String text;
        private final float score;

        public SearchResult(String id, String text, float score) {
            this.id = id;
            this.text = text;
            this.score = score;
        }

        public String getId() { return id; }
        public String getText() { return text; }
        public float getScore() { return score; }
    }

    /**
     * Store chunks with their embeddings in Pinecone with batch processing
     */
    public void storeChunks(List<String> chunks, List<double[]> embeddings, String documentId) throws IOException {
        if (chunks.size() != embeddings.size()) {
            throw new IllegalArgumentException("Chunks and embeddings lists must have the same size");
        }

        log.info("Storing {} chunks for document {} in Pinecone", chunks.size(), documentId);

        // Process in batches to avoid timeouts and request size limits
        int batchSize = 50; // Reduce batch size to avoid timeouts
        int totalBatches = (chunks.size() + batchSize - 1) / batchSize;

        for (int batchIndex = 0; batchIndex < totalBatches; batchIndex++) {
            int startIndex = batchIndex * batchSize;
            int endIndex = Math.min(startIndex + batchSize, chunks.size());

            log.info("Processing batch {}/{}: chunks {}-{}",
                    batchIndex + 1, totalBatches, startIndex, endIndex - 1);

            List<String> batchChunks = chunks.subList(startIndex, endIndex);
            List<double[]> batchEmbeddings = embeddings.subList(startIndex, endIndex);

            storeChunksBatch(batchChunks, batchEmbeddings, documentId, startIndex);
        }

        log.info("Successfully stored all {} chunks for document {}", chunks.size(), documentId);
    }

    private void storeChunksBatch(List<String> chunks, List<double[]> embeddings, String documentId, int startIndex) throws IOException {
        String indexUrl = "https://" + indexHost + "/vectors/upsert";

        ObjectNode requestBody = mapper.createObjectNode();
        ArrayNode vectors = mapper.createArrayNode();

        for (int i = 0; i < chunks.size(); i++) {
            String chunkId = generateChunkId(documentId, startIndex + i, chunks.get(i));

            ObjectNode vector = mapper.createObjectNode();
            vector.put("id", chunkId);

            ArrayNode values = mapper.createArrayNode();
            for (double value : embeddings.get(i)) {
                values.add(value);
            }
            vector.set("values", values);

            // Store metadata including the original text
            ObjectNode metadata = mapper.createObjectNode();
            metadata.put("text", chunks.get(i));
            metadata.put("document_id", documentId);
            metadata.put("chunk_index", startIndex + i);
            vector.set("metadata", metadata);

            vectors.add(vector);
        }

        requestBody.set("vectors", vectors);

        Request request = new Request.Builder()
                .url(indexUrl)
                .addHeader("Api-Key", apiKey)
                .addHeader("Content-Type", "application/json")
                .post(RequestBody.create(requestBody.toString(), MediaType.parse("application/json")))
                .build();

        int maxRetries = 3;
        for (int attempt = 1; attempt <= maxRetries; attempt++) {
            try (Response response = http.newCall(request).execute()) {
                if (response.isSuccessful()) {
                    log.debug("Successfully stored batch of {} chunks", chunks.size());
                    return;
                } else {
                    String errorBody = response.body() != null ? response.body().string() : "Unknown error";
                    if (attempt == maxRetries) {
                        throw new IOException("Failed to store chunks in Pinecone after " + maxRetries +
                                " attempts: " + response.code() + " - " + errorBody);
                    } else {
                        log.warn("Attempt {}/{} failed: {} - {}. Retrying...",
                                attempt, maxRetries, response.code(), errorBody);
                        Thread.sleep(1000 * attempt); // Exponential backoff
                    }
                }
            } catch (Exception e) {
                if (e instanceof IOException) {
                    if (attempt == maxRetries) {
                        throw (IOException) e;
                    } else {
                        log.warn("Attempt {}/{} failed with exception: {}. Retrying...",
                                attempt, maxRetries, e.getMessage());
                        try {
                            Thread.sleep(1000 * attempt);
                        } catch (InterruptedException ie) {
                            Thread.currentThread().interrupt();
                            throw new IOException("Interrupted while retrying", ie);
                        }
                    }
                } else {
                    throw new IOException("Unexpected error during upload", e);
                }
            }
        }
    }

    /**
     * Search for similar chunks using query embedding
     */
    public List<SearchResult> searchSimilarChunks(double[] queryEmbedding, int topK) throws IOException {
        String indexUrl = "https://" + indexHost + "/query";

        ObjectNode requestBody = mapper.createObjectNode();
        requestBody.put("topK", topK);
        requestBody.put("includeMetadata", true);
        requestBody.put("includeValues", false);

        ArrayNode vector = mapper.createArrayNode();
        for (double value : queryEmbedding) {
            vector.add(value);
        }
        requestBody.set("vector", vector);

        Request request = new Request.Builder()
                .url(indexUrl)
                .addHeader("Api-Key", apiKey)
                .addHeader("Content-Type", "application/json")
                .post(RequestBody.create(requestBody.toString(), MediaType.parse("application/json")))
                .build();

        try (Response response = http.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                String errorBody = response.body() != null ? response.body().string() : "Unknown error";
                throw new IOException("Failed to search Pinecone: " + response.code() + " - " + errorBody);
            }

            JsonNode responseBody = mapper.readTree(response.body().string());
            JsonNode matches = responseBody.get("matches");

            List<SearchResult> results = new ArrayList<>();
            if (matches != null && matches.isArray()) {
                for (JsonNode match : matches) {
                    String id = match.get("id").asText();
                    float score = match.get("score").floatValue();
                    JsonNode metadata = match.get("metadata");
                    String text = metadata != null ? metadata.get("text").asText("") : "";

                    results.add(new SearchResult(id, text, score));
                }
            }

            log.info("Found {} similar chunks", results.size());
            return results;
        }
    }

    /**
     * Check if document chunks already exist in Pinecone
     */
    public boolean documentExists(String documentId) throws IOException {
        String indexUrl = "https://" + indexHost + "/query";

        ObjectNode requestBody = mapper.createObjectNode();
        requestBody.put("topK", 1);
        requestBody.put("includeMetadata", true);
        requestBody.put("includeValues", false);

        // Create a dummy vector for querying (we just want to check metadata)
        ArrayNode dummyVector = mapper.createArrayNode();
        for (int i = 0; i < 768; i++) { // Assuming 768-dimensional embeddings
            dummyVector.add(0.0);
        }
        requestBody.set("vector", dummyVector);

        // Filter by document_id
        ObjectNode filter = mapper.createObjectNode();
        filter.put("document_id", documentId);
        requestBody.set("filter", filter);

        Request request = new Request.Builder()
                .url(indexUrl)
                .addHeader("Api-Key", apiKey)
                .addHeader("Content-Type", "application/json")
                .post(RequestBody.create(requestBody.toString(), MediaType.parse("application/json")))
                .build();

        try (Response response = http.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                log.warn("Failed to check document existence: {}", response.code());
                return false;
            }

            JsonNode responseBody = mapper.readTree(response.body().string());
            JsonNode matches = responseBody.get("matches");

            return matches != null && matches.isArray() && matches.size() > 0;
        }
    }

    /**
     * Delete vectors for a specific document
     */
    public void deleteDocument(String documentId) throws IOException {
        String indexUrl = "https://" + indexHost + "/vectors/delete";

        ObjectNode requestBody = mapper.createObjectNode();
        ObjectNode filter = mapper.createObjectNode();
        filter.put("document_id", documentId);
        requestBody.set("filter", filter);

        Request request = new Request.Builder()
                .url(indexUrl)
                .addHeader("Api-Key", apiKey)
                .addHeader("Content-Type", "application/json")
                .post(RequestBody.create(requestBody.toString(), MediaType.parse("application/json")))
                .build();

        try (Response response = http.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                String errorBody = response.body() != null ? response.body().string() : "Unknown error";
                throw new IOException("Failed to delete document from Pinecone: " + response.code() + " - " + errorBody);
            }
            log.info("Successfully deleted document {} from Pinecone", documentId);
        }
    }

    /**
     * Generate a unique chunk ID based on document ID, chunk index, and content hash
     */
    private String generateChunkId(String documentId, int chunkIndex, String chunkContent) {
        try {
            MessageDigest digest = MessageDigest.getInstance("MD5");
            String input = documentId + "_" + chunkIndex + "_" + chunkContent;
            byte[] hash = digest.digest(input.getBytes());
            StringBuilder hexString = new StringBuilder();

            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) {
                    hexString.append('0');
                }
                hexString.append(hex);
            }

            return documentId + "_" + chunkIndex + "_" + hexString.toString().substring(0, 8);
        } catch (NoSuchAlgorithmException e) {
            // Fallback to simple concatenation
            return documentId + "_" + chunkIndex + "_" + Math.abs(chunkContent.hashCode());
        }
    }
}