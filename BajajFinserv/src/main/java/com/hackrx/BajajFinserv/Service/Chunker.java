package com.hackrx.BajajFinserv.Service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import java.util.ArrayList;
import java.util.List;

@Service
public class Chunker {
    @Value("${rag.chunkChars:1400}")
    private int chunkChars;

    @Value("${rag.chunkOverlap:200}")
    private int overlap;

    public List<String> chunk(String text) {
        List<String> chunks = new ArrayList<>();
        int n = text.length();
        int i = 0;
        while (i < n) {
            int end = Math.min(i + chunkChars, n);
            chunks.add(text.substring(i, end));
            if (end == n) break;
            i = Math.max(end - overlap, i + 1);
        }
        return chunks;
    }
}

