package com.ckdcare.assistant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;

/**
 * Loads the knowledge base into pgvector once (idempotent): the KDIGO 2024 guideline PDF and the hospital
 * CKD-MBD protocol notes. A source whose chunks already exist is not re-embedded. Chunks keep title, page
 * and section metadata so answers can cite their source. Embeddings are computed locally (ONNX).
 */
@Service
public class GuidelineIngestionService {

    public enum State { NOT_CONFIGURED, NOT_STARTED, INGESTING, READY, FAILED }

    private static final Logger log = LoggerFactory.getLogger(GuidelineIngestionService.class);
    private static final Pattern HEADING = Pattern.compile("^(Recommendation|Practice Point|Table|Figure)\\s+\\d+(\\.\\d+)*.*",
            Pattern.CASE_INSENSITIVE);
    private static final int BATCH = 50;

    private final VectorStore vectorStore;
    private final JdbcTemplate jdbc;
    private final AssistantProperties props;
    private final String table;
    private final boolean configured;
    private final AtomicReference<State> state = new AtomicReference<>(State.NOT_STARTED);
    private final AtomicInteger chunks = new AtomicInteger();

    public GuidelineIngestionService(VectorStore vectorStore, JdbcTemplate jdbc, AssistantProperties props,
                                     @Value("${spring.ai.openai.api-key:}") String apiKey,
                                     @Value("${spring.ai.vectorstore.pgvector.table-name:vector_store}") String table) {
        this.vectorStore = vectorStore;
        this.jdbc = jdbc;
        this.props = props;
        this.table = table.replaceAll("[^A-Za-z0-9_]", "");
        this.configured = apiKey != null && !apiKey.isBlank() && !apiKey.startsWith("not-configured");
        if (!configured) {
            state.set(State.NOT_CONFIGURED);
        }
    }

    public boolean isConfigured() {
        return configured;
    }

    public State state() {
        return state.get();
    }

    public int chunkCount() {
        return chunks.get();
    }

    @Async
    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        if (!configured) {
            log.warn("GROQ_API_KEY is not set – the guideline assistant is disabled");
            return;
        }
        boolean guidelineMissing = countExisting(props.sourceId()) == 0;
        boolean notesMissing = notesOutdated();
        if (!guidelineMissing && !notesMissing) {
            chunks.set(countAll());
            state.set(State.READY);
            log.info("Knowledge base already indexed ({} chunks)", chunks.get());
        } else if (props.ingestOnStartup()) {
            ingest(guidelineMissing, notesMissing);
        }
    }

    /** Re-index on demand (administrators): removes the old chunks of this source and loads the PDF again. */
    @Async
    public void reindex() {
        if (!configured || state.get() == State.INGESTING) {
            return;
        }
        jdbc.update("DELETE FROM " + table + " WHERE metadata->>'source' IN (?, ?)", props.sourceId(), props.protocolSourceId());
        chunks.set(0);
        ingest(true, true);
    }

    synchronized void ingest(boolean guideline, boolean notes) {
        state.set(State.INGESTING);
        try {
            if (notes) {
                jdbc.update("DELETE FROM " + table + " WHERE metadata->>'source' = ?", props.protocolSourceId());
                List<Document> noteChunks = new TokenTextSplitter().apply(readProtocolNotes());
                store(noteChunks);
                log.info("Protocol notes indexed: {} chunks", noteChunks.size());
            }
            if (guideline) {
                log.info("Indexing guideline {}", props.guideline().getFilename());
                List<Document> pages = new PagePdfDocumentReader(props.guideline()).get();
                List<Document> sections = new ArrayList<>();
                for (Document page : pages) {
                    sections.addAll(splitBySection(page));
                }
                List<Document> finalChunks = new TokenTextSplitter().apply(sections);
                store(finalChunks);
                log.info("Guideline indexed: {} pages, {} chunks", pages.size(), finalChunks.size());
            }
            chunks.set(countAll());
            state.set(State.READY);
        } catch (Exception e) {
            state.set(State.FAILED);
            log.error("Knowledge base indexing failed: {}", e.getMessage(), e);
        }
    }

    private void store(List<Document> docs) {
        for (int i = 0; i < docs.size(); i += BATCH) {
            vectorStore.add(docs.subList(i, Math.min(i + BATCH, docs.size())));
        }
    }

    /** One document per "##"/"###" section of the markdown notes. */
    private List<Document> readProtocolNotes() throws java.io.IOException {
        String text = props.protocolNotes().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        List<Document> out = new ArrayList<>();
        String section = "Overview";
        StringBuilder buffer = new StringBuilder();
        for (String line : text.split("\\R")) {
            if (line.startsWith("## ") || line.startsWith("### ")) {
                addNote(out, buffer, section);
                section = line.replaceFirst("^#+\\s*", "").trim();
            }
            buffer.append(line).append('\n');
        }
        addNote(out, buffer, section);
        return out;
    }

    private void addNote(List<Document> out, StringBuilder buffer, String section) {
        String content = buffer.toString().trim();
        buffer.setLength(0);
        if (content.length() < 40) {
            return;
        }
        Map<String, Object> meta = new HashMap<>();
        meta.put("source", props.protocolSourceId());
        meta.put("title", props.protocolSourceTitle());
        meta.put("page", "");
        meta.put("section", section);
        meta.put("url", "");
        meta.put("version", notesVersion());
        out.add(new Document(content, meta));
    }

    private List<Document> splitBySection(Document page) {
        String text = page.getText();
        if (text == null || text.isBlank()) {
            return List.of();
        }
        Object pageNo = page.getMetadata().getOrDefault("page_number", page.getMetadata().get("page"));
        List<Document> out = new ArrayList<>();
        StringBuilder buffer = new StringBuilder();
        String section = "General";
        for (String raw : text.split("\\R")) {
            String line = raw.trim();
            if (line.isEmpty()) {
                continue;
            }
            if (HEADING.matcher(line).matches() && buffer.length() > 200) {
                out.add(chunk(buffer.toString(), pageNo, section));
                buffer.setLength(0);
            }
            if (HEADING.matcher(line).matches()) {
                section = line.length() > 120 ? line.substring(0, 120) : line;
            }
            buffer.append(line).append('\n');
        }
        if (!buffer.isEmpty()) {
            out.add(chunk(buffer.toString(), pageNo, section));
        }
        return out;
    }

    private Document chunk(String content, Object page, String section) {
        Map<String, Object> meta = new HashMap<>();
        meta.put("source", props.sourceId());
        meta.put("title", props.sourceTitle());
        meta.put("page", page == null ? "?" : page.toString());
        meta.put("section", section);
        meta.put("url", props.sourceUrl());
        return new Document(content.trim(), meta);
    }

    private int countExisting(String sourceId) {
        try {
            Integer n = jdbc.queryForObject("SELECT count(*) FROM " + table + " WHERE metadata->>'source' = ?",
                    Integer.class, sourceId);
            return n == null ? 0 : n;
        } catch (Exception e) {
            log.warn("Could not read vector store: {}", e.getMessage());
            return 0;
        }
    }

    /** The notes are small: they are re-indexed whenever the file's content changes (version = content hash). */
    private boolean notesOutdated() {
        try {
            Integer n = jdbc.queryForObject("SELECT count(*) FROM " + table
                    + " WHERE metadata->>'source' = ? AND metadata->>'version' = ?", Integer.class,
                    props.protocolSourceId(), notesVersion());
            return n == null || n == 0;
        } catch (Exception e) {
            return true;
        }
    }

    private String notesVersion() {
        try {
            byte[] digest = java.security.MessageDigest.getInstance("SHA-256")
                    .digest(props.protocolNotes().getContentAsByteArray());
            return java.util.HexFormat.of().formatHex(digest, 0, 8);
        } catch (Exception e) {
            return "unknown";
        }
    }

    private int countAll() {
        return countExisting(props.sourceId()) + countExisting(props.protocolSourceId());
    }
}
