//package com.hackrx.BajajFinserv.Service;
//
//import org.apache.pdfbox.Loader;
//import org.apache.pdfbox.pdmodel.PDDocument;
//import org.apache.pdfbox.text.PDFTextStripper;
//import org.springframework.stereotype.Service;
//
//import java.io.InputStream;
//import java.net.URL;
//import java.nio.file.Files;
//import java.nio.file.Path;
//
//@Service
//public class DocumentService {
//
//    public String fetchAndExtractText(String pdfUrl) throws Exception {
//        Path tempFile = Files.createTempFile("pdf-download", ".pdf");
//        try (InputStream in = new URL(pdfUrl).openStream()) {
//            Files.copy(in, tempFile, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
//        }
//
//        try (PDDocument doc = Loader.loadPDF(tempFile.toFile())) {
//            int pages = doc.getNumberOfPages();
//
//            PDFTextStripper stripper = new PDFTextStripper();
//            stripper.setStartPage(1);
//            stripper.setEndPage(pages);
//
//            String text = stripper.getText(doc);
//            return text.replaceAll("\\s+\n", "\n")
//                    .replaceAll("[\\t\\r]+", " ")
//                    .trim();
//        } finally {
//            Files.deleteIfExists(tempFile);
//        }
//    }
//}


package com.hackrx.BajajFinserv.Service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;
import lombok.extern.slf4j.Slf4j;

import java.io.InputStream;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

@Slf4j
@Service
public class DocumentService {

    /**
     * Fetch and extract text from a PDF - supports both URLs and local file paths
     */
    public String fetchAndExtractText(String pdfSource) throws Exception {
        log.info("Processing PDF source: {}", pdfSource);

        Path tempFile;
        boolean isUrl = pdfSource.startsWith("http://") || pdfSource.startsWith("https://");

        if (isUrl) {
            // Handle URL - download to temp file
            tempFile = Files.createTempFile("pdf-download", ".pdf");
            try (InputStream in = new URL(pdfSource).openStream()) {
                Files.copy(in, tempFile, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                log.info("Downloaded PDF from URL to temporary file");
            }
        } else {
            // Handle local file path
            Path localPath = Paths.get(pdfSource);
            if (!Files.exists(localPath)) {
                throw new IllegalArgumentException("Local PDF file does not exist: " + pdfSource);
            }
            if (!Files.isReadable(localPath)) {
                throw new IllegalArgumentException("Local PDF file is not readable: " + pdfSource);
            }
            tempFile = localPath;
            log.info("Using local PDF file: {}", pdfSource);
        }

        try (PDDocument doc = Loader.loadPDF(tempFile.toFile())) {
            int pages = doc.getNumberOfPages();
            log.info("PDF has {} pages", pages);

            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setStartPage(1);
            stripper.setEndPage(pages);

            String text = stripper.getText(doc);
            String cleanedText = text.replaceAll("\\s+\n", "\n")
                    .replaceAll("[\\t\\r]+", " ")
                    .trim();

            log.info("Extracted {} characters from PDF", cleanedText.length());
            return cleanedText;
        } finally {
            // Only delete if it was a temporary file (downloaded from URL)
            if (isUrl) {
                Files.deleteIfExists(tempFile);
                log.debug("Cleaned up temporary file");
            }
        }
    }

    /**
     * Store uploaded file temporarily and return the path
     */
    public String storeTemporaryFile(InputStream inputStream, String originalFilename) throws Exception {
        String fileExtension = "";
        if (originalFilename != null && originalFilename.contains(".")) {
            fileExtension = originalFilename.substring(originalFilename.lastIndexOf("."));
        }

        Path tempFile = Files.createTempFile("uploaded-pdf", fileExtension);
        Files.copy(inputStream, tempFile, java.nio.file.StandardCopyOption.REPLACE_EXISTING);

        log.info("Stored uploaded file temporarily: {}", tempFile.toString());
        return tempFile.toString();
    }
}
