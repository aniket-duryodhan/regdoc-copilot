package com.aniket.regdoc.qa;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

import com.aniket.regdoc.config.RetrievalProperties;

/**
 * Retrieval-augmented question answering with numbered citations.
 *
 * 1. Embed the question and pull the top-k most similar chunks from pgvector.
 * 2. Number the chunks [1]..[k] and send them to the LLM as the only allowed context.
 * 3. Return the answer together with the sources so a reviewer can verify every claim.
 */
@Service
public class QaService {

    private static final Logger log = LoggerFactory.getLogger(QaService.class);

    public static final String NOT_FOUND = "I could not find this in the uploaded documents.";

    private static final String SYSTEM_PROMPT = """
            You are RegDoc Copilot, an assistant for regulatory and compliance documents.
            Rules:
            - Answer ONLY from the numbered context passages you are given.
            - Cite every factual statement with its passage number in square brackets, for example [2].
            - Be concise and precise; quote exact field names, deadlines and article numbers when present.
            - If the passages do not contain the answer, reply exactly: "I could not find this in the uploaded documents."
            """;

    private final ChatClient chatClient;
    private final VectorStore vectorStore;
    private final RetrievalProperties retrieval;

    public QaService(ChatClient.Builder chatClientBuilder, VectorStore vectorStore, RetrievalProperties retrieval) {
        this.chatClient = chatClientBuilder.defaultSystem(SYSTEM_PROMPT).build();
        this.vectorStore = vectorStore;
        this.retrieval = retrieval;
    }

    public AskResponse ask(String question) {
        long start = System.currentTimeMillis();

        List<Document> hits = vectorStore.similaritySearch(SearchRequest.builder()
                .query(question)
                .topK(retrieval.topK())
                .similarityThreshold(retrieval.similarityThreshold())
                .build());

        if (hits == null || hits.isEmpty()) {
            // Guardrail: no relevant context means no LLM call, so the model cannot invent an answer.
            return new AskResponse(NOT_FOUND, List.of(), System.currentTimeMillis() - start);
        }

        String context = IntStream.range(0, hits.size())
                .mapToObj(i -> "[" + (i + 1) + "] (" + describe(hits.get(i)) + ")\n" + hits.get(i).getText())
                .collect(Collectors.joining("\n\n"));

        String answer = chatClient.prompt()
                .user("Context passages:\n\n" + context + "\n\nQuestion: " + question)
                .call()
                .content();

        List<AskResponse.Source> sources = new ArrayList<>();
        for (int i = 0; i < hits.size(); i++) {
            Document hit = hits.get(i);
            sources.add(new AskResponse.Source(
                    i + 1,
                    String.valueOf(hit.getMetadata().getOrDefault("source", "unknown")),
                    hit.getMetadata().get(PagePdfDocumentReader.METADATA_START_PAGE_NUMBER),
                    hit.getScore(),
                    snippet(hit.getText())));
        }

        long latency = System.currentTimeMillis() - start;
        log.info("Answered in {} ms using {} passages", latency, hits.size());
        return new AskResponse(answer, sources, latency);
    }

    private static String describe(Document doc) {
        Object source = doc.getMetadata().getOrDefault("source", "unknown");
        Object page = doc.getMetadata().get(PagePdfDocumentReader.METADATA_START_PAGE_NUMBER);
        return page == null ? source.toString() : source + ", page " + page;
    }

    private static String snippet(String text) {
        if (text == null) {
            return "";
        }
        String clean = text.replaceAll("\\s+", " ").trim();
        return clean.length() <= 200 ? clean : clean.substring(0, 200) + "...";
    }
}
