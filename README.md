# RegDoc Copilot

**Ask questions about regulatory PDFs and get answers with page-level citations.**

Regulatory teams (pharma, fintech) spend hours searching long guidance documents such as the EMA Article 57 / XEVMPD guidance. RegDoc Copilot is a retrieval-augmented generation (RAG) service: upload the PDFs, ask a question in plain English, and get a short answer where every claim cites the exact passage and page it came from.

## How it works

```mermaid
flowchart LR
    A[PDF upload] --> B[Page reader]
    B --> C[500-token chunks]
    C --> D[Embeddings]
    D --> E[(pgvector)]
    Q[Question] --> F[Embed + top-k search]
    E --> F
    F -->|no relevant chunk| N[Refuse: not found]
    F --> G[LLM with numbered context]
    G --> H[Answer + citations]
```

## Features

- **Cited answers:** every statement is tagged `[n]`, and the response lists file, page, score and snippet for each passage.
- **Grounding guardrail:** if no chunk passes the similarity threshold, the LLM is never called and the API refuses.
- **Built-in evals:** `POST /api/eval` runs a golden question set, including an out-of-scope question that must be refused, and reports pass rate and latency.
- **Production basics:** input validation, HNSW index, actuator health/metrics, latency logging.

## Tech stack

Java 21 · Spring Boot 3.4 · Spring AI 1.0 · OpenAI (gpt-4o-mini, text-embedding-3-small) · PostgreSQL + pgvector · Docker

## Run it locally

```bash
docker compose up -d
export OPENAI_API_KEY=your-key
mvn spring-boot:run
```

Upload a PDF:

```bash
curl -F "file=@guidance.pdf" http://localhost:8080/api/documents
```

Ask a question:

```bash
curl -X POST http://localhost:8080/api/ask \
  -H "Content-Type: application/json" \
  -d '{"question":"What does XEVMPD stand for?"}'
```

Run the evaluation:

```bash
curl -X POST http://localhost:8080/api/eval
```

Edit `src/main/resources/eval/eval-set.json` to add questions for your own documents.

## Design decisions

| Decision | Why |
| --- | --- |
| One document per PDF page before chunking | Keeps page numbers in metadata so citations point to a page |
| 500-token chunks | Precise retrieval while keeping a rule and its context together |
| Similarity threshold before calling the LLM | Cheapest and most reliable hallucination guard |
| Temperature 0.1 | Regulatory answers must be consistent, not creative |
| Evals as an API | Lets you re-run quality checks after every prompt or chunking change |

## Roadmap

- Hybrid search (BM25 + vector) and re-ranking
- Streaming responses
- Multi-tenant document collections with access control
- Swap OpenAI for AWS Bedrock for data-residency needs
