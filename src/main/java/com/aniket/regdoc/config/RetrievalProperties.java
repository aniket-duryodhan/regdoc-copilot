package com.aniket.regdoc.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Retrieval tuning knobs, bound from {@code regdoc.retrieval.*}.
 *
 * @param topK                how many chunks to send to the LLM as context
 * @param similarityThreshold minimum cosine similarity (0-1) for a chunk to count as relevant
 */
@ConfigurationProperties(prefix = "regdoc.retrieval")
public record RetrievalProperties(int topK, double similarityThreshold) {
}
