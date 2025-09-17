package com.hackrx.BajajFinserv.Service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;

@Service
public class DocumentService {

    public String fetchAndExtractText(String pdfUrl) throws Exception {
        Path tempFile = Files.createTempFile("pdf-download", ".pdf");
        try (InputStream in = new URL(pdfUrl).openStream()) {
            Files.copy(in, tempFile, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }

        try (PDDocument doc = Loader.loadPDF(tempFile.toFile())) {
            int pages = doc.getNumberOfPages();

            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setStartPage(1);
            stripper.setEndPage(pages);

            String text = stripper.getText(doc);
            return text.replaceAll("\\s+\n", "\n")
                    .replaceAll("[\\t\\r]+", " ")
                    .trim();
        } finally {
            Files.deleteIfExists(tempFile);
        }
    }
}
