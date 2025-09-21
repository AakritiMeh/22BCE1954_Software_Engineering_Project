//package com.hackrx.BajajFinserv.Service;
//
//public class FileUploadService {
//}
package com.hackrx.BajajFinserv.Service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;

@Slf4j
@Service
public class FileUploadService {

    // Store uploaded file paths temporarily (in production, use a proper cache or database)
    private final Map<String, String> uploadedFiles = new ConcurrentHashMap<>();

    /**
     * Store mapping between file ID and actual file path
     */
    public void storeFileMapping(String fileId, String filePath) {
        uploadedFiles.put(fileId, filePath);
        log.info("Stored file mapping: {} -> {}", fileId, filePath);
    }

    /**
     * Resolve file ID to actual path, or return the input if it's already a path/URL
     */
    public String resolveFilePath(String fileIdOrPath) {
        log.info("Resolving file path for: {}", fileIdOrPath);

        // If it looks like a file ID (starts with "file_"), try to resolve it
        if (fileIdOrPath.startsWith("file_")) {
            String resolvedPath = uploadedFiles.get(fileIdOrPath);
            if (resolvedPath != null) {
                log.info("Resolved file ID {} to path: {}", fileIdOrPath, resolvedPath);
                return resolvedPath;
            } else {
                log.warn("File ID {} not found in uploaded files map", fileIdOrPath);
                return fileIdOrPath; // Fallback to original
            }
        }

        // Otherwise, assume it's a direct path or URL
        log.info("Treating as direct path/URL: {}", fileIdOrPath);
        return fileIdOrPath;
    }

    /**
     * Check if a file ID exists
     */
    public boolean fileExists(String fileId) {
        return uploadedFiles.containsKey(fileId);
    }

    /**
     * Get file path for a file ID (returns null if not found)
     */
    public String getFilePath(String fileId) {
        return uploadedFiles.get(fileId);
    }

    /**
     * Remove a file mapping (for cleanup)
     */
    public void removeFileMapping(String fileId) {
        String removedPath = uploadedFiles.remove(fileId);
        if (removedPath != null) {
            log.info("Removed file mapping: {} -> {}", fileId, removedPath);
        }
    }

    /**
     * Get all uploaded file IDs (for debugging)
     */
    public Map<String, String> getAllFileMappings() {
        return new ConcurrentHashMap<>(uploadedFiles);
    }
}