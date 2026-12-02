package com.aniket.regdoc.ingest;

import java.io.IOException;
import java.util.List;
import java.util.Objects;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.ExtractedTextFormatter;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.reader.pdf.config.PdfDocumentReaderConfig;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * Turns an uploaded PDF into embedded, searchable chunks.
 *
 * Pipeline: PDF -> one Document per page (keeps page numbers for citations)
 * -> ~500-token chunks -> embeddings -> pgvector.
 */
@Service
public class IngestionService {

    private static final Logger log = LoggerFactory.getLogger(IngestionService.class);

    private final VectorStore vectorStore;

    // 500-token chunks: small enough for precise retrieval, large enough to keep a rule and its context together.
    private final TokenTextSplitter splitter = new TokenTextSplitter(500, 200, 10, 5000, true);

    public IngestionService(VectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    public IngestResult ingest(MultipartFile file) throws IOException {
        String fileName = Objects.requireNonNullElse(file.getOriginalFilename(), "document.pdf");
        long start = System.currentTimeMillis();

        Resource resource = new ByteArrayResource(file.getBytes()) {
            @Override
            public String getFilename() {
                return fileName;
            }
        };

        PagePdfDocumentReader reader = new PagePdfDocumentReader(resource,
                PdfDocumentReaderConfig.builder()
                        .withPageExtractedTextFormatter(ExtractedTextFormatter.builder()
                                .withNumberOfTopTextLinesToDelete(0)
                                .build())
                        .withPagesPerDocument(1)
                        .build());

        List<Document> pages = reader.get();
        List<Document> chunks = splitter.apply(pages);
        chunks.forEach(chunk -> chunk.getMetadata().put("source", fileName));

        vectorStore.add(chunks);

        long took = System.currentTimeMillis() - start;
        log.info("Ingested {}: {} pages, {} chunks in {} ms", fileName, pages.size(), chunks.size(), took);
        return new IngestResult(fileName, pages.size(), chunks.size(), took);
    }

    public record IngestResult(String fileName, int pages, int chunks, long tookMs) {
    }
}
