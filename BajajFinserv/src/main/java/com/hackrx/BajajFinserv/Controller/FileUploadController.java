//package com.hackrx.BajajFinserv.Controller;
//
//public class FileUploadController {
//}
//
//package com.hackrx.BajajFinserv.Controller;
//
//import com.hackrx.BajajFinserv.DTOs.FileUploadResponse;
//import com.hackrx.BajajFinserv.Service.DocumentService;
//import lombok.extern.slf4j.Slf4j;
//import org.springframework.http.HttpStatus;
//import org.springframework.http.MediaType;
//import org.springframework.http.ResponseEntity;
//import org.springframework.web.bind.annotation.*;
//        import org.springframework.web.multipart.MultipartFile;
//
//import java.util.HashMap;
//import java.util.Map;
//import java.util.concurrent.ConcurrentHashMap;
//
//@Slf4j
//@RestController
//@RequestMapping("/hackrx")
//public class FileUploadController {
//
//    private final DocumentService documentService;
//    // Store uploaded file paths temporarily (in production, use a proper cache or database)
//    private final Map<String, String> uploadedFiles = new ConcurrentHashMap<>();
//
//    public FileUploadController(DocumentService documentService) {
//        this.documentService = documentService;
//    }
//
//    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
//    public ResponseEntity<?> uploadFile(@RequestParam("file") MultipartFile file) {
//        log.info("Received file upload request: {}", file.getOriginalFilename());
//
//        try {
//            // Validate file
//            if (file.isEmpty()) {
//                return ResponseEntity.badRequest()
//                        .body(Map.of("error", "File is empty"));
//            }
//
//            // Check if it's a PDF
//            String contentType = file.getContentType();
//            if (contentType == null || !contentType.equals("application/pdf")) {
//                return ResponseEntity.badRequest()
//                        .body(Map.of("error", "Only PDF files are supported"));
//            }
//
//            // Store the file temporarily
//            String tempFilePath = documentService.storeTemporaryFile(
//                    file.getInputStream(),
//                    file.getOriginalFilename()
//            );
//
//            // Generate a unique identifier for this file
//            String fileId = "file_" + System.currentTimeMillis() + "_" + Math.abs(file.getOriginalFilename().hashCode());
//            uploadedFiles.put(fileId, tempFilePath);
//
//            // Return the file identifier (which will be used as the "URL" in the existing system)
//            FileUploadResponse response = new FileUploadResponse(fileId, file.getOriginalFilename(), tempFilePath);
//
//            log.info("File uploaded successfully: {} -> {}", file.getOriginalFilename(), fileId);
//            return ResponseEntity.ok(response);
//
//        } catch (Exception e) {
//            log.error("Error uploading file", e);
//            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
//                    .body(Map.of("error", "Failed to upload file: " + e.getMessage()));
//        }
//    }
//
//    @GetMapping("/health")
//    public ResponseEntity<Map<String, String>> healthCheck() {
//        Map<String, String> response = new HashMap<>();
//        response.put("status", "UP");
//        response.put("service", "HackRX RAG API");
//        response.put("timestamp", java.time.Instant.now().toString());
//        return ResponseEntity.ok(response);
//    }
//
//    @GetMapping("/files/{fileId}")
//    public ResponseEntity<?> getFileInfo(@PathVariable String fileId) {
//        String filePath = uploadedFiles.get(fileId);
//        if (filePath == null) {
//            return ResponseEntity.notFound().build();
//        }
//
//        return ResponseEntity.ok(Map.of(
//                "fileId", fileId,
//                "path", filePath,
//                "exists", java.nio.file.Files.exists(java.nio.file.Paths.get(filePath))
//        ));
//    }
//
//    // Method to resolve file ID to actual path (for internal use)
//    public String resolveFilePath(String fileIdOrPath) {
//        // If it looks like a file ID, try to resolve it
//        if (fileIdOrPath.startsWith("file_")) {
//            return uploadedFiles.getOrDefault(fileIdOrPath, fileIdOrPath);
//        }
//        // Otherwise, assume it's a direct path or URL
//        return fileIdOrPath;
//    }
//
//
//}

package com.hackrx.BajajFinserv.Controller;

import com.hackrx.BajajFinserv.DTOs.FileUploadResponse;
import com.hackrx.BajajFinserv.Service.DocumentService;
import com.hackrx.BajajFinserv.Service.FileUploadService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/hackrx")
public class FileUploadController {

    private final DocumentService documentService;
    private final FileUploadService fileUploadService;

    public FileUploadController(DocumentService documentService, FileUploadService fileUploadService) {
        this.documentService = documentService;
        this.fileUploadService = fileUploadService;
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> uploadFile(@RequestParam("file") MultipartFile file) {
        log.info("Received file upload request: {}", file.getOriginalFilename());

        try {
            // Validate file
            if (file.isEmpty()) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "File is empty"));
            }

            // Check if it's a PDF
            String contentType = file.getContentType();
            if (contentType == null || !contentType.equals("application/pdf")) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "Only PDF files are supported"));
            }

            // Store the file temporarily
            String tempFilePath = documentService.storeTemporaryFile(
                    file.getInputStream(),
                    file.getOriginalFilename()
            );

            // Generate a unique identifier for this file
            String fileId = "file_" + System.currentTimeMillis() + "_" + Math.abs(file.getOriginalFilename().hashCode());

            // Store the mapping between file ID and actual path
            fileUploadService.storeFileMapping(fileId, tempFilePath);

            // Return the file identifier (which will be used as the "URL" in the existing system)
            FileUploadResponse response = new FileUploadResponse(fileId, file.getOriginalFilename(), tempFilePath);

            log.info("File uploaded successfully: {} -> {} (stored at: {})",
                    file.getOriginalFilename(), fileId, tempFilePath);
            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("Error uploading file", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to upload file: " + e.getMessage()));
        }
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> healthCheck() {
        Map<String, String> response = new HashMap<>();
        response.put("status", "UP");
        response.put("service", "HackRX RAG API");
        response.put("timestamp", java.time.Instant.now().toString());
        return ResponseEntity.ok(response);
    }

    @GetMapping("/files/{fileId}")
    public ResponseEntity<?> getFileInfo(@PathVariable String fileId) {
        String filePath = fileUploadService.getFilePath(fileId);
        if (filePath == null) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok(Map.of(
                "fileId", fileId,
                "path", filePath,
                "exists", java.nio.file.Files.exists(java.nio.file.Paths.get(filePath))
        ));
    }

    @GetMapping("/files")
    public ResponseEntity<Map<String, String>> getAllFiles() {
        return ResponseEntity.ok(fileUploadService.getAllFileMappings());
    }
}