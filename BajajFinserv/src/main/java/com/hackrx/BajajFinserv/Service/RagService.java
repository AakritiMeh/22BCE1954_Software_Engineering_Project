//package com.hackrx.BajajFinserv.Service;
//
//import com.hackrx.BajajFinserv.DTOs.RunRequest;
//import com.hackrx.BajajFinserv.DTOs.RunResponse;
//import lombok.extern.slf4j.Slf4j;
//import org.springframework.beans.factory.annotation.Qualifier;
//import org.springframework.beans.factory.annotation.Value;
//import org.springframework.stereotype.Service;
//
//import java.io.IOException;
//import java.util.ArrayList;
//import java.util.List;
//import java.util.concurrent.Callable;
//import java.util.stream.Collectors;
//import java.util.stream.IntStream;
//
//@Slf4j
//@Service
//public class RagService {
//
//    private final DocumentService docService;
//    private final Chunker chunker;
//    private final GeminiClient geminiChunks;
//    private final GeminiClient geminiQuestions;
//
//    @Value("${rag.topK:6}")
//    private int topK;
//
//    public RagService(
//            DocumentService docService,
//            Chunker chunker,
//            @Qualifier("geminiChunks") GeminiClient geminiChunks,
//            @Qualifier("geminiQuestions") GeminiClient geminiQuestions) {
//        this.docService = docService;
//        this.chunker = chunker;
//        this.geminiChunks = geminiChunks;
//        this.geminiQuestions = geminiQuestions;
//    }
//
//    public RunResponse answerQuestions(RunRequest req) {
//        try {
//            log.info("RagService: starting answerQuestions with {}", req);
//
//            String allText = docService.fetchAndExtractText(req.getDocuments());
//            log.info("Extracted {} characters", allText.length());
//
//            List<String> chunks = chunker.chunk(allText);
//            log.info("Created {} chunks", chunks.size());
//
//
//            List<double[]> chunkVecs = new ArrayList<>(chunks.size());
//            for (String chunk : chunks) {
//                try {
//                    chunkVecs.add(geminiChunks.embed(chunk));
//                } catch (IOException e) {
//                    log.error("Failed to embed chunk: {}", e.getMessage());
//                    chunkVecs.add(new double[0]);
//                } catch (Exception e) {
//                    log.error("Unexpected error while embedding chunk", e);
//                    chunkVecs.add(new double[0]);
//                }
//            }
//            log.info("Embedded {} chunks", chunkVecs.size());
//
//            List<String> answers = new ArrayList<>();
//            for (String question : req.getQuestions()) {
//                log.info("Starting chunks for question: {}", question);
//
//                double[] qv;
//                try {
//                    qv = geminiQuestions.embed(question);
//                } catch (IOException e) {
//                    log.error("Failed to embed question '{}': {}", question, e.getMessage());
//                    answers.add("Error: " + e.getMessage());
//                    continue;
//                } catch (Exception e) {
//                    log.error("Unexpected error embedding question '{}'", question, e);
//                    answers.add("Unexpected error: " + e.getMessage());
//                    continue;
//                }
//
//                List<Integer> idx = IntStream.range(0, chunks.size())
//                        .boxed()
//                        .sorted((i, j) -> Double.compare(
//                                Cosine.sim(qv, chunkVecs.get(j)),
//                                Cosine.sim(qv, chunkVecs.get(i))))
//                        .limit(topK)
//                        .toList();
//
//                String combinedContext = idx.stream()
//                        .map(chunks::get)
//                        .collect(Collectors.joining("\n\n"));
//
//                log.info("Chunks retrieved, calling answerWithContext...");
//
//
//                String ans = callWithRetry(() ->
//                        geminiQuestions.answerWithContext(question, List.of(combinedContext))
//                ).trim();
//
//                log.info("Q: {} | A: {}", question, ans);
//                answers.add(ans);
//            }
//
//            return new RunResponse(answers);
//
//        } catch (Exception e) {
//            log.error("Error during processing", e);
//            if (e instanceof InterruptedException) {
//                Thread.currentThread().interrupt();
//            }
//            return new RunResponse(List.of((
//                    "Failed to process request: " + e.getMessage()
//            )));
//        }
//    }
//
//    private <T> T callWithRetry(Callable<T> task) throws Exception {
//        int maxRetries = 5;
//        long waitTime = 1000;
//
//        for (int i = 0; i < maxRetries; i++) {
//            try {
//                return task.call();
//            } catch (IOException e) {
//                if (e.getMessage() != null && e.getMessage().contains("429")) {
//                    log.warn("Rate limit hit (429). Retrying in {} ms... (Attempt {}/{})", waitTime, i + 1, maxRetries);
//                    Thread.sleep(waitTime);
//                    waitTime *= 2;
//                } else {
//
//                    throw e;
//                }
//            }
//        }
//
//
//        throw new IOException("Failed to execute task after " + maxRetries + " retries due to persistent rate limits.");
//    }
//}







//package com.hackrx.BajajFinserv.Service;
//
//import com.hackrx.BajajFinserv.DTOs.RunRequest;
//import com.hackrx.BajajFinserv.DTOs.RunResponse;
//import lombok.extern.slf4j.Slf4j;
//import org.springframework.beans.factory.annotation.Qualifier;
//import org.springframework.beans.factory.annotation.Value;
//import org.springframework.stereotype.Service;
//
//import java.io.IOException;
//import java.security.MessageDigest;
//import java.security.NoSuchAlgorithmException;
//import java.util.ArrayList;
//import java.util.List;
//import java.util.concurrent.Callable;
//import java.util.stream.Collectors;
//
//@Slf4j
//@Service
//public class RagService {
//
//    private final DocumentService docService;
//    private final Chunker chunker;
//    private final GeminiClient geminiChunks;
//    private final GeminiClient geminiQuestions;
//    private final PineconeClient pineconeClient;
//
//    @Value("${rag.topK:6}")
//    private int topK;
//
//    public RagService(
//            DocumentService docService,
//            Chunker chunker,
//            @Qualifier("geminiChunks") GeminiClient geminiChunks,
//            @Qualifier("geminiQuestions") GeminiClient geminiQuestions,
//            PineconeClient pineconeClient) {
//        this.docService = docService;
//        this.chunker = chunker;
//        this.geminiChunks = geminiChunks;
//        this.geminiQuestions = geminiQuestions;
//        this.pineconeClient = pineconeClient;
//    }
//
//    public RunResponse answerQuestions(RunRequest req) {
//        try {
//            log.info("RagService: starting answerQuestions with {}", req);
//
//            // Generate a document ID from the URL for caching purposes
//            String documentId = generateDocumentId(req.getDocuments());
//            log.info("Generated document ID: {}", documentId);
//
//            // Check if document is already processed and stored in Pinecone
//            boolean documentExists = false;
//            try {
//                documentExists = pineconeClient.documentExists(documentId);
//                log.info("Document exists in Pinecone: {}", documentExists);
//            } catch (IOException e) {
//                log.warn("Failed to check document existence in Pinecone: {}", e.getMessage());
//            }
//
//            // If document doesn't exist in Pinecone, process and store it
//            if (!documentExists) {
//                log.info("Document not found in Pinecone, processing and storing...");
//                processAndStoreDocument(req.getDocuments(), documentId);
//            } else {
//                log.info("Document already exists in Pinecone, skipping processing");
//            }
//
//            // Answer questions using Pinecone search
//            List<String> answers = new ArrayList<>();
//            for (String question : req.getQuestions()) {
//                log.info("Processing question: {}", question);
//
//                double[] questionEmbedding;
//                try {
//                    questionEmbedding = callWithRetry(() -> geminiQuestions.embed(question));
//                } catch (Exception e) {
//                    log.error("Failed to embed question '{}': {}", question, e.getMessage());
//                    answers.add("Error: Failed to process question - " + e.getMessage());
//                    continue;
//                }
//
//                // Search for similar chunks in Pinecone
//                List<PineconeClient.SearchResult> searchResults;
//                try {
//                    searchResults = pineconeClient.searchSimilarChunks(questionEmbedding, topK);
//                } catch (IOException e) {
//                    log.error("Failed to search Pinecone for question '{}': {}", question, e.getMessage());
//                    answers.add("Error: Failed to retrieve relevant context - " + e.getMessage());
//                    continue;
//                }
//
//                if (searchResults.isEmpty()) {
//                    log.warn("No relevant chunks found for question: {}", question);
//                    answers.add("No relevant information found in the document.");
//                    continue;
//                }
//
//                // Combine top chunks as context
//                String combinedContext = searchResults.stream()
//                        .map(PineconeClient.SearchResult::getText)
//                        .collect(Collectors.joining("\n\n"));
//
//                log.info("Retrieved {} chunks from Pinecone for question", searchResults.size());
//
//                // Generate answer using context
//                try {
//                    String answer = callWithRetry(() ->
//                            geminiQuestions.answerWithContext(question, List.of(combinedContext))
//                    ).trim();
//
//                    log.info("Q: {} | A: {}", question, answer);
//                    answers.add(answer);
//                } catch (Exception e) {
//                    log.error("Failed to generate answer for question '{}': {}", question, e.getMessage());
//                    answers.add("Error: Failed to generate answer - " + e.getMessage());
//                }
//            }
//
//            return new RunResponse(answers);
//
//        } catch (Exception e) {
//            log.error("Error during processing", e);
//            if (e instanceof InterruptedException) {
//                Thread.currentThread().interrupt();
//            }
//            return new RunResponse(List.of(
//                    "Failed to process request: " + e.getMessage()
//            ));
//        }
//    }
//
//    private void processAndStoreDocument(String documentUrl, String documentId) throws Exception {
//        // Extract text from document
//        String allText = docService.fetchAndExtractText(documentUrl);
//        log.info("Extracted {} characters from document", allText.length());
//
//        // Create chunks
//        List<String> chunks = chunker.chunk(allText);
//        log.info("Created {} chunks", chunks.size());
//
//        // Generate embeddings for all chunks
//        List<double[]> chunkEmbeddings = new ArrayList<>(chunks.size());
//        for (int i = 0; i < chunks.size(); i++) {
//            String chunk = chunks.get(i);
//            try {
//                double[] embedding = callWithRetry(() -> geminiChunks.embed(chunk));
//                chunkEmbeddings.add(embedding);
//                log.debug("Embedded chunk {} of {}", i + 1, chunks.size());
//            } catch (Exception e) {
//                log.error("Failed to embed chunk {}: {}", i, e.getMessage());
//                throw new RuntimeException("Failed to embed chunk " + i, e);
//            }
//        }
//
//        log.info("Successfully embedded all {} chunks", chunkEmbeddings.size());
//
//        // Store chunks and embeddings in Pinecone
//        try {
//            pineconeClient.storeChunks(chunks, chunkEmbeddings, documentId);
//            log.info("Successfully stored {} chunks in Pinecone", chunks.size());
//        } catch (IOException e) {
//            log.error("Failed to store chunks in Pinecone: {}", e.getMessage());
//            throw new RuntimeException("Failed to store chunks in Pinecone", e);
//        }
//    }
//
//    private String generateDocumentId(String documentUrl) {
//        try {
//            MessageDigest digest = MessageDigest.getInstance("MD5");
//            byte[] hash = digest.digest(documentUrl.getBytes());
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
//            return "doc_" + hexString.toString();
//        } catch (NoSuchAlgorithmException e) {
//            // Fallback to hashCode
//            return "doc_" + Math.abs(documentUrl.hashCode());
//        }
//    }
//
//    private <T> T callWithRetry(Callable<T> task) throws Exception {
//        int maxRetries = 5;
//        long waitTime = 1000;
//
//        for (int i = 0; i < maxRetries; i++) {
//            try {
//                return task.call();
//            } catch (IOException e) {
//                if (e.getMessage() != null && e.getMessage().contains("429")) {
//                    log.warn("Rate limit hit (429). Retrying in {} ms... (Attempt {}/{})", waitTime, i + 1, maxRetries);
//                    Thread.sleep(waitTime);
//                    waitTime *= 2;
//                } else {
//                    throw e;
//                }
//            }
//        }
//
//        throw new IOException("Failed to execute task after " + maxRetries + " retries due to persistent rate limits.");
//    }
//}


//package com.hackrx.BajajFinserv.Service;
//
//import com.hackrx.BajajFinserv.DTOs.RunRequest;
//import com.hackrx.BajajFinserv.DTOs.RunResponse;
//import lombok.extern.slf4j.Slf4j;
//import org.springframework.beans.factory.annotation.Qualifier;
//import org.springframework.beans.factory.annotation.Value;
//import org.springframework.stereotype.Service;
//
//import java.io.IOException;
//import java.security.MessageDigest;
//import java.security.NoSuchAlgorithmException;
//import java.util.ArrayList;
//import java.util.List;
//import java.util.concurrent.Callable;
//import java.util.stream.Collectors;
//
//@Slf4j
//@Service
//public class RagService {
//
//    private final DocumentService docService;
//    private final Chunker chunker;
//    private final GeminiClient geminiChunks;
//    private final GeminiClient geminiQuestions;
//    private final PineconeClient pineconeClient;
//
//    @Value("${rag.topK:6}")
//    private int topK;
//
//    public RagService(
//            DocumentService docService,
//            Chunker chunker,
//            @Qualifier("geminiChunks") GeminiClient geminiChunks,
//            @Qualifier("geminiQuestions") GeminiClient geminiQuestions,
//            PineconeClient pineconeClient) {
//        this.docService = docService;
//        this.chunker = chunker;
//        this.geminiChunks = geminiChunks;
//        this.geminiQuestions = geminiQuestions;
//        this.pineconeClient = pineconeClient;
//    }
//
//    public RunResponse answerQuestions(RunRequest req) {
//        try {
//            log.info("=== DEBUG: RagService starting ===");
//            log.info("Request: {}", req);
//
//            // Generate document ID
//            String documentId = generateDocumentId(req.getDocuments());
//            log.info("=== DEBUG: Generated document ID: {} ===", documentId);
//
//            // Check if document exists in Pinecone
//            boolean documentExists = false;
//            try {
//                documentExists = pineconeClient.documentExists(documentId);
//                log.info("=== DEBUG: Document exists in Pinecone: {} ===", documentExists);
//            } catch (IOException e) {
//                log.error("=== DEBUG: Failed to check document existence: {} ===", e.getMessage());
//            }
//
//            // Process document if it doesn't exist
//            if (!documentExists) {
//                log.info("=== DEBUG: Processing and storing document ===");
//                processAndStoreDocument(req.getDocuments(), documentId);
//            } else {
//                log.info("=== DEBUG: Skipping document processing - already exists ===");
//            }
//
//            // Answer questions
//            List<String> answers = new ArrayList<>();
//            for (String question : req.getQuestions()) {
//                log.info("=== DEBUG: Processing question: {} ===", question);
//
//                // Embed question
//                double[] questionEmbedding;
//                try {
//                    questionEmbedding = callWithRetry(() -> geminiQuestions.embed(question));
//                    log.info("=== DEBUG: Question embedding dimensions: {} ===", questionEmbedding.length);
//                    log.info("=== DEBUG: First 3 embedding values: [{}, {}, {}] ===",
//                            questionEmbedding[0], questionEmbedding[1], questionEmbedding[2]);
//                } catch (Exception e) {
//                    log.error("=== DEBUG: Failed to embed question: {} ===", e.getMessage());
//                    answers.add("Error: Failed to process question - " + e.getMessage());
//                    continue;
//                }
//
//                // Search Pinecone
//                List<PineconeClient.SearchResult> searchResults;
//                try {
//                    searchResults = pineconeClient.searchSimilarChunks(questionEmbedding, topK);
//                    log.info("=== DEBUG: Pinecone search returned {} results ===", searchResults.size());
//
//                    for (int i = 0; i < Math.min(3, searchResults.size()); i++) {
//                        PineconeClient.SearchResult result = searchResults.get(i);
//                        log.info("=== DEBUG: Result {}: ID={}, Score={}, Text preview='{}'... ===",
//                                i, result.getId(), result.getScore(),
//                                result.getText().substring(0, Math.min(100, result.getText().length())));
//                    }
//                } catch (IOException e) {
//                    log.error("=== DEBUG: Pinecone search failed: {} ===", e.getMessage());
//                    answers.add("Error: Failed to retrieve relevant context - " + e.getMessage());
//                    continue;
//                }
//
//                if (searchResults.isEmpty()) {
//                    log.warn("=== DEBUG: No search results found ===");
//                    answers.add("No relevant information found in the document.");
//                    continue;
//                }
//
//                // Combine context
//                String combinedContext = searchResults.stream()
//                        .map(PineconeClient.SearchResult::getText)
//                        .collect(Collectors.joining("\n\n"));
//
//                log.info("=== DEBUG: Combined context length: {} characters ===", combinedContext.length());
//                log.info("=== DEBUG: Context preview: {}... ===",
//                        combinedContext.substring(0, Math.min(200, combinedContext.length())));
//
//                // Generate answer
//                try {
//                    String answer = callWithRetry(() ->
//                            geminiQuestions.answerWithContext(question, List.of(combinedContext))
//                    ).trim();
//
//                    log.info("=== DEBUG: Generated answer: {} ===", answer);
//                    answers.add(answer);
//                } catch (Exception e) {
//                    log.error("=== DEBUG: Failed to generate answer: {} ===", e.getMessage());
//                    answers.add("Error: Failed to generate answer - " + e.getMessage());
//                }
//            }
//
//            log.info("=== DEBUG: Final answers: {} ===", answers);
//            return new RunResponse(answers);
//
//        } catch (Exception e) {
//            log.error("=== DEBUG: Top-level error ===", e);
//            if (e instanceof InterruptedException) {
//                Thread.currentThread().interrupt();
//            }
//            return new RunResponse(List.of("Failed to process request: " + e.getMessage()));
//        }
//    }
//
//    private void processAndStoreDocument(String documentUrl, String documentId) throws Exception {
//        log.info("=== DEBUG: Starting document processing ===");
//
//        // Extract text
//        String allText = docService.fetchAndExtractText(documentUrl);
//        log.info("=== DEBUG: Extracted {} characters ===", allText.length());
//        log.info("=== DEBUG: Text preview: {}... ===",
//                allText.substring(0, Math.min(300, allText.length())));
//
//        // Create chunks
//        List<String> chunks = chunker.chunk(allText);
//        log.info("=== DEBUG: Created {} chunks ===", chunks.size());
//
//        for (int i = 0; i < Math.min(3, chunks.size()); i++) {
//            log.info("=== DEBUG: Chunk {}: {} characters - '{}...' ===",
//                    i, chunks.get(i).length(),
//                    chunks.get(i).substring(0, Math.min(100, chunks.get(i).length())));
//        }
//
//        // Generate embeddings
//        List<double[]> chunkEmbeddings = new ArrayList<>();
//        for (int i = 0; i < chunks.size(); i++) {
//            try {
//                double[] embedding = callWithRetry(() -> geminiChunks.embed(chunks.get(i)));
//                chunkEmbeddings.add(embedding);
//                log.info("=== DEBUG: Embedded chunk {} - dimensions: {} ===", i, embedding.length);
//            } catch (Exception e) {
//                log.error("=== DEBUG: Failed to embed chunk {}: {} ===", i, e.getMessage());
//                throw new RuntimeException("Failed to embed chunk " + i, e);
//            }
//        }
//
//        // Store in Pinecone
//        try {
//            pineconeClient.storeChunks(chunks, chunkEmbeddings, documentId);
//            log.info("=== DEBUG: Successfully stored all chunks in Pinecone ===");
//        } catch (IOException e) {
//            log.error("=== DEBUG: Failed to store in Pinecone: {} ===", e.getMessage());
//            throw new RuntimeException("Failed to store chunks in Pinecone", e);
//        }
//    }
//
//    private String generateDocumentId(String documentUrl) {
//        try {
//            MessageDigest digest = MessageDigest.getInstance("MD5");
//            byte[] hash = digest.digest(documentUrl.getBytes());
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
//            return "doc_" + hexString.toString();
//        } catch (NoSuchAlgorithmException e) {
//            return "doc_" + Math.abs(documentUrl.hashCode());
//        }
//    }
//
//    private <T> T callWithRetry(Callable<T> task) throws Exception {
//        int maxRetries = 5;
//        long waitTime = 1000;
//
//        for (int i = 0; i < maxRetries; i++) {
//            try {
//                return task.call();
//            } catch (IOException e) {
//                if (e.getMessage() != null && e.getMessage().contains("429")) {
//                    log.warn("Rate limit hit (429). Retrying in {} ms... (Attempt {}/{})", waitTime, i + 1, maxRetries);
//                    Thread.sleep(waitTime);
//                    waitTime *= 2;
//                } else {
//                    throw e;
//                }
//            }
//        }
//
//        throw new IOException("Failed to execute task after " + maxRetries + " retries due to persistent rate limits.");
//    }
//}


//package com.hackrx.BajajFinserv.Service;
//
//import com.hackrx.BajajFinserv.Controller.FileUploadController;
//import com.hackrx.BajajFinserv.DTOs.RunRequest;
//import com.hackrx.BajajFinserv.DTOs.RunResponse;
//import lombok.extern.slf4j.Slf4j;
//import org.springframework.beans.factory.annotation.Qualifier;
//import org.springframework.beans.factory.annotation.Value;
//import org.springframework.stereotype.Service;

//import java.io.IOException;
//import java.security.MessageDigest;
//import java.security.NoSuchAlgorithmException;
//import java.util.ArrayList;
//import java.util.List;
//import java.util.concurrent.Callable;
//import java.util.stream.Collectors;
//
//@Slf4j
//@Service
//public class RagService {
//
//    private final DocumentService docService;
//    private final Chunker chunker;
//    private final GeminiClient geminiChunks;
//    private final GeminiClient geminiQuestions;
//    private final PineconeClient pineconeClient;
//    private final FileUploadController fileUploadController;
//
//    @Value("${rag.topK:6}")
//    private int topK;
//
//    public RagService(
//            DocumentService docService,
//            Chunker chunker,
//            @Qualifier("geminiChunks") GeminiClient geminiChunks,
//            @Qualifier("geminiQuestions") GeminiClient geminiQuestions,
//            PineconeClient pineconeClient,
//            FileUploadController fileUploadController) {
//        this.docService = docService;
//        this.chunker = chunker;
//        this.geminiChunks = geminiChunks;
//        this.geminiQuestions = geminiQuestions;
//        this.pineconeClient = pineconeClient;
//        this.fileUploadController = fileUploadController;
//    }
//
//    public RunResponse answerQuestions(RunRequest req) {
//        try {
//            log.info("RagService: starting answerQuestions with {}", req);
//
//            // Resolve the document path (could be URL, file ID, or direct path)
//            String documentPath = fileUploadController.resolveFilePath(req.getDocuments());
//            log.info("Resolved document path: {}", documentPath);
//
//            // Generate a document ID from the resolved path for caching purposes
//            String documentId = generateDocumentId(documentPath);
//            log.info("Generated document ID: {}", documentId);
//
//            // Check if document is already processed and stored in Pinecone
//            boolean documentExists = false;
//            try {
//                documentExists = pineconeClient.documentExists(documentId);
//                log.info("Document exists in Pinecone: {}", documentExists);
//            } catch (IOException e) {
//                log.warn("Failed to check document existence in Pinecone: {}", e.getMessage());
//            }
//
//            // If document doesn't exist in Pinecone, process and store it
//            if (!documentExists) {
//                log.info("Document not found in Pinecone, processing and storing...");
//                processAndStoreDocument(documentPath, documentId);
//            } else {
//                log.info("Document already exists in Pinecone, skipping processing");
//            }
//
//            // Answer questions using Pinecone search
//            List<String> answers = new ArrayList<>();
//            for (String question : req.getQuestions()) {
//                log.info("Processing question: {}", question);
//
//                double[] questionEmbedding;
//                try {
//                    questionEmbedding = callWithRetry(() -> geminiQuestions.embed(question));
//                } catch (Exception e) {
//                    log.error("Failed to embed question '{}': {}", question, e.getMessage());
//                    answers.add("Error: Failed to process question - " + e.getMessage());
//                    continue;
//                }
//
//                // Search for similar chunks in Pinecone
//                List<PineconeClient.SearchResult> searchResults;
//                try {
//                    searchResults = pineconeClient.searchSimilarChunks(questionEmbedding, topK);
//                } catch (IOException e) {
//                    log.error("Failed to search Pinecone for question '{}': {}", question, e.getMessage());
//                    answers.add("Error: Failed to retrieve relevant context - " + e.getMessage());
//                    continue;
//                }
//
//                if (searchResults.isEmpty()) {
//                    log.warn("No relevant chunks found for question: {}", question);
//                    answers.add("No relevant information found in the document.");
//                    continue;
//                }
//
//                // Combine top chunks as context
//                String combinedContext = searchResults.stream()
//                        .map(PineconeClient.SearchResult::getText)
//                        .collect(Collectors.joining("\n\n"));
//
//                log.info("Retrieved {} chunks from Pinecone for question", searchResults.size());
//
//                // Generate answer using context
//                try {
//                    String answer = callWithRetry(() ->
//                            geminiQuestions.answerWithContext(question, List.of(combinedContext))
//                    ).trim();
//
//                    log.info("Q: {} | A: {}", question, answer);
//                    answers.add(answer);
//                } catch (Exception e) {
//                    log.error("Failed to generate answer for question '{}': {}", question, e.getMessage());
//                    answers.add("Error: Failed to generate answer - " + e.getMessage());
//                }
//            }
//
//            return new RunResponse(answers);
//
//        } catch (Exception e) {
//            log.error("Error during processing", e);
//            if (e instanceof InterruptedException) {
//                Thread.currentThread().interrupt();
//            }
//            return new RunResponse(List.of(
//                    "Failed to process request: " + e.getMessage()
//            ));
//        }
//    }
//
//    private void processAndStoreDocument(String documentPath, String documentId) throws Exception {
//        // Extract text from document (now supports both URLs and local files)
//        String allText = docService.fetchAndExtractText(documentPath);
//        log.info("Extracted {} characters from document", allText.length());
//
//        // Create chunks
//        List<String> chunks = chunker.chunk(allText);
//        log.info("Created {} chunks", chunks.size());
//
//        // Generate embeddings for all chunks
//        List<double[]> chunkEmbeddings = new ArrayList<>(chunks.size());
//        for (int i = 0; i < chunks.size(); i++) {
//            String chunk = chunks.get(i);
//            try {
//                double[] embedding = callWithRetry(() -> geminiChunks.embed(chunk));
//                chunkEmbeddings.add(embedding);
//                log.debug("Embedded chunk {} of {}", i + 1, chunks.size());
//            } catch (Exception e) {
//                log.error("Failed to embed chunk {}: {}", i, e.getMessage());
//                throw new RuntimeException("Failed to embed chunk " + i, e);
//            }
//        }
//
//        log.info("Successfully embedded all {} chunks", chunkEmbeddings.size());
//
//        // Store chunks and embeddings in Pinecone
//        try {
//            pineconeClient.storeChunks(chunks, chunkEmbeddings, documentId);
//            log.info("Successfully stored {} chunks in Pinecone", chunks.size());
//        } catch (IOException e) {
//            log.error("Failed to store chunks in Pinecone: {}", e.getMessage());
//            throw new RuntimeException("Failed to store chunks in Pinecone", e);
//        }
//    }
//
//    private String generateDocumentId(String documentPath) {
//        try {
//            MessageDigest digest = MessageDigest.getInstance("MD5");
//            byte[] hash = digest.digest(documentPath.getBytes());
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
//            return "doc_" + hexString.toString();
//        } catch (NoSuchAlgorithmException e) {
//            // Fallback to hashCode
//            return "doc_" + Math.abs(documentPath.hashCode());
//        }
//    }
//
//    private <T> T callWithRetry(Callable<T> task) throws Exception {
//        int maxRetries = 5;
//        long waitTime = 1000;
//
//        for (int i = 0; i < maxRetries; i++) {
//            try {
//                return task.call();
//            } catch (IOException e) {
//                if (e.getMessage() != null && e.getMessage().contains("429")) {
//                    log.warn("Rate limit hit (429). Retrying in {} ms... (Attempt {}/{})", waitTime, i + 1, maxRetries);
//                    Thread.sleep(waitTime);
//                    waitTime *= 2;
//                } else {
//                    throw e;
//                }
//            }
//        }
//
//        throw new IOException("Failed to execute task after " + maxRetries + " retries due to persistent rate limits.");
//    }
//}


package com.hackrx.BajajFinserv.Service;

import com.hackrx.BajajFinserv.DTOs.RunRequest;
import com.hackrx.BajajFinserv.DTOs.RunResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.stream.Collectors;

@Slf4j
@Service
public class RagService {

    private final DocumentService docService;
    private final Chunker chunker;
    private final GeminiClient geminiChunks;
    private final GeminiClient geminiQuestions;
    private final PineconeClient pineconeClient;
    private final FileUploadService fileUploadService;

    @Value("${rag.topK:6}")
    private int topK;

    public RagService(
            DocumentService docService,
            Chunker chunker,
            @Qualifier("geminiChunks") GeminiClient geminiChunks,
            @Qualifier("geminiQuestions") GeminiClient geminiQuestions,
            PineconeClient pineconeClient,
            FileUploadService fileUploadService) {
        this.docService = docService;
        this.chunker = chunker;
        this.geminiChunks = geminiChunks;
        this.geminiQuestions = geminiQuestions;
        this.pineconeClient = pineconeClient;
        this.fileUploadService = fileUploadService;
    }

    public RunResponse answerQuestions(RunRequest req) {
        try {
            log.info("RagService: starting answerQuestions with {}", req);

            // Resolve the document path (could be URL, file ID, or direct path)
            String documentPath = fileUploadService.resolveFilePath(req.getDocuments());
            log.info("Resolved document path: {} -> {}", req.getDocuments(), documentPath);

            // Generate a document ID from the resolved path for caching purposes
            String documentId = generateDocumentId(documentPath);
            log.info("Generated document ID: {}", documentId);

            // Check if document is already processed and stored in Pinecone
            boolean documentExists = false;
            try {
                documentExists = pineconeClient.documentExists(documentId);
                log.info("Document exists in Pinecone: {}", documentExists);
            } catch (IOException e) {
                log.warn("Failed to check document existence in Pinecone: {}", e.getMessage());
            }

            // If document doesn't exist in Pinecone, process and store it
            if (!documentExists) {
                log.info("Document not found in Pinecone, processing and storing...");
                processAndStoreDocument(documentPath, documentId);
            } else {
                log.info("Document already exists in Pinecone, skipping processing");
            }

            // Answer questions using Pinecone search
            List<String> answers = new ArrayList<>();
            for (String question : req.getQuestions()) {
                log.info("Processing question: {}", question);

                double[] questionEmbedding;
                try {
                    questionEmbedding = callWithRetry(() -> geminiQuestions.embed(question));
                } catch (Exception e) {
                    log.error("Failed to embed question '{}': {}", question, e.getMessage());
                    answers.add("Error: Failed to process question - " + e.getMessage());
                    continue;
                }

                // Search for similar chunks in Pinecone
                List<PineconeClient.SearchResult> searchResults;
                try {
                    searchResults = pineconeClient.searchSimilarChunks(questionEmbedding, topK);
                } catch (IOException e) {
                    log.error("Failed to search Pinecone for question '{}': {}", question, e.getMessage());
                    answers.add("Error: Failed to retrieve relevant context - " + e.getMessage());
                    continue;
                }

                if (searchResults.isEmpty()) {
                    log.warn("No relevant chunks found for question: {}", question);
                    answers.add("No relevant information found in the document.");
                    continue;
                }

                // Combine top chunks as context
                String combinedContext = searchResults.stream()
                        .map(PineconeClient.SearchResult::getText)
                        .collect(Collectors.joining("\n\n"));

                log.info("Retrieved {} chunks from Pinecone for question", searchResults.size());

                // Generate answer using context
                try {
                    String answer = callWithRetry(() ->
                            geminiQuestions.answerWithContext(question, List.of(combinedContext))
                    ).trim();

                    log.info("Q: {} | A: {}", question, answer);
                    answers.add(answer);
                } catch (Exception e) {
                    log.error("Failed to generate answer for question '{}': {}", question, e.getMessage());
                    answers.add("Error: Failed to generate answer - " + e.getMessage());
                }
            }

            return new RunResponse(answers);

        } catch (Exception e) {
            log.error("Error during processing", e);
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            return new RunResponse(List.of(
                    "Failed to process request: " + e.getMessage()
            ));
        }
    }

    private void processAndStoreDocument(String documentPath, String documentId) throws Exception {
        // Extract text from document (now supports both URLs and local files)
        String allText = docService.fetchAndExtractText(documentPath);
        log.info("Extracted {} characters from document", allText.length());

        // Create chunks
        List<String> chunks = chunker.chunk(allText);
        log.info("Created {} chunks", chunks.size());

        // Generate embeddings for all chunks
        List<double[]> chunkEmbeddings = new ArrayList<>(chunks.size());
        for (int i = 0; i < chunks.size(); i++) {
            String chunk = chunks.get(i);
            try {
                double[] embedding = callWithRetry(() -> geminiChunks.embed(chunk));
                chunkEmbeddings.add(embedding);
                log.debug("Embedded chunk {} of {}", i + 1, chunks.size());
            } catch (Exception e) {
                log.error("Failed to embed chunk {}: {}", i, e.getMessage());
                throw new RuntimeException("Failed to embed chunk " + i, e);
            }
        }

        log.info("Successfully embedded all {} chunks", chunkEmbeddings.size());

        // Store chunks and embeddings in Pinecone
        try {
            pineconeClient.storeChunks(chunks, chunkEmbeddings, documentId);
            log.info("Successfully stored {} chunks in Pinecone", chunks.size());
        } catch (IOException e) {
            log.error("Failed to store chunks in Pinecone: {}", e.getMessage());
            throw new RuntimeException("Failed to store chunks in Pinecone", e);
        }
    }

    private String generateDocumentId(String documentPath) {
        try {
            MessageDigest digest = MessageDigest.getInstance("MD5");
            byte[] hash = digest.digest(documentPath.getBytes());
            StringBuilder hexString = new StringBuilder();

            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) {
                    hexString.append('0');
                }
                hexString.append(hex);
            }

            return "doc_" + hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            // Fallback to hashCode
            return "doc_" + Math.abs(documentPath.hashCode());
        }
    }

    private <T> T callWithRetry(Callable<T> task) throws Exception {
        int maxRetries = 5;
        long waitTime = 1000;

        for (int i = 0; i < maxRetries; i++) {
            try {
                return task.call();
            } catch (IOException e) {
                if (e.getMessage() != null && e.getMessage().contains("429")) {
                    log.warn("Rate limit hit (429). Retrying in {} ms... (Attempt {}/{})", waitTime, i + 1, maxRetries);
                    Thread.sleep(waitTime);
                    waitTime *= 2;
                } else {
                    throw e;
                }
            }
        }

        throw new IOException("Failed to execute task after " + maxRetries + " retries due to persistent rate limits.");
    }
}