package com.aniket.regdoc.eval;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import com.aniket.regdoc.qa.AskResponse;
import com.aniket.regdoc.qa.QaService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Runs a small golden question set against the live pipeline.
 *
 * A case passes when:
 * - answerable questions: the answer contains every expected keyword AND cites at least one source;
 * - out-of-scope questions (expectNotFound): the system refuses instead of making something up.
 */
@Service
public class EvalService {

    private final QaService qaService;
    private final ObjectMapper objectMapper;

    public EvalService(QaService qaService, ObjectMapper objectMapper) {
        this.qaService = qaService;
        this.objectMapper = objectMapper;
    }

    public EvalReport run() throws IOException {
        List<EvalCase> cases;
        try (InputStream in = new ClassPathResource("eval/eval-set.json").getInputStream()) {
            cases = objectMapper.readValue(in, new TypeReference<>() {
            });
        }

        List<CaseResult> results = new ArrayList<>();
        long totalLatency = 0;
        int passed = 0;

        for (EvalCase evalCase : cases) {
            AskResponse response = qaService.ask(evalCase.question());
            totalLatency += response.latencyMs();

            boolean pass;
            String reason;
            if (evalCase.expectNotFound()) {
                pass = response.answer().contains(QaService.NOT_FOUND);
                reason = pass ? "correctly refused" : "answered an out-of-scope question";
            } else {
                String answer = response.answer().toLowerCase(Locale.ROOT);
                List<String> missing = evalCase.expectedKeywords().stream()
                        .filter(k -> !answer.contains(k.toLowerCase(Locale.ROOT)))
                        .toList();
                boolean cited = !response.sources().isEmpty() && response.answer().matches("(?s).*\\[\\d+].*");
                pass = missing.isEmpty() && cited;
                reason = pass ? "ok" : (missing.isEmpty() ? "no citation" : "missing " + missing);
            }

            if (pass) {
                passed++;
            }
            results.add(new CaseResult(evalCase.question(), pass, reason, response.latencyMs()));
        }

        double passRate = cases.isEmpty() ? 0 : (double) passed / cases.size();
        long avgLatency = cases.isEmpty() ? 0 : totalLatency / cases.size();
        return new EvalReport(cases.size(), passed, passRate, avgLatency, results);
    }

    public record EvalCase(String question, List<String> expectedKeywords, boolean expectNotFound) {
        public EvalCase {
            expectedKeywords = expectedKeywords == null ? List.of() : expectedKeywords;
        }
    }

    public record CaseResult(String question, boolean passed, String reason, long latencyMs) {
    }

    public record EvalReport(int total, int passed, double passRate, long avgLatencyMs, List<CaseResult> results) {
    }
}
