package com.ckdcare.assistant;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class AssistantController {

    private final AssistantService assistant;
    private final GuidelineIngestionService ingestion;

    public AssistantController(AssistantService assistant, GuidelineIngestionService ingestion) {
        this.assistant = assistant;
        this.ingestion = ingestion;
    }

    public record Question(@NotBlank(message = "Type a question") @Size(max = 1000, message = "Keep questions under 1000 characters")
                           String question) {
    }

    @PostMapping("/api/assistant/ask")
    AssistantService.Answer ask(@Valid @RequestBody Question q) {
        return assistant.ask(q.question());
    }

    @GetMapping("/api/assistant/status")
    Map<String, Object> status() {
        return Map.of("configured", ingestion.isConfigured(), "state", ingestion.state(), "chunks", ingestion.chunkCount());
    }

    @PostMapping("/api/admin/assistant/reindex")
    @ResponseStatus(HttpStatus.ACCEPTED)
    Map<String, String> reindex() {
        ingestion.reindex();
        return Map.of("message", "Re-indexing started");
    }
}
