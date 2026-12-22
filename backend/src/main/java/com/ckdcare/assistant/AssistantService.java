package com.ckdcare.assistant;

import com.ckdcare.common.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** FR-12: retrieval-augmented answers from the KDIGO 2024 guideline and the hospital CKD-MBD protocol notes. */
@Service
public class AssistantService {

    private static final Logger log = LoggerFactory.getLogger(AssistantService.class);

    private static final String SYSTEM_PROMPT = """
            You are the guideline assistant of CKD Care, a training tool for junior doctors who manage
            chronic kidney disease (CKD) patients on hemodialysis.
            Answer ONLY from the numbered excerpts provided by the user message. They come from two sources:
            the KDIGO 2024 CKD guideline and the hospital CKD-MBD protocol notes used by CKD Care.
            Say which source you rely on when it matters (e.g. "the hospital protocol says ...").
            - Cite the excerpts you use with their numbers in square brackets, e.g. [1] or [2][3].
            - If the excerpts do not contain the answer, say that the guideline excerpts do not cover it
              and suggest what to look up; do not invent recommendations, doses or numbers.
            - Be concise (at most about 200 words), use plain clinical English and short bullet points when helpful.
            - This is educational support; remind the user to confirm decisions with the attending doctor
              when the question is about treating a patient.
            """;

    private final ChatClient chatClient;
    private final VectorStore vectorStore;
    private final GuidelineIngestionService ingestion;
    private final IdentifierGuard guard;
    private final AssistantProperties props;

    public AssistantService(ChatClient.Builder chatClientBuilder, VectorStore vectorStore,
                            GuidelineIngestionService ingestion, IdentifierGuard guard, AssistantProperties props) {
        this.chatClient = chatClientBuilder.defaultSystem(SYSTEM_PROMPT).build();
        this.vectorStore = vectorStore;
        this.ingestion = ingestion;
        this.guard = guard;
        this.props = props;
    }

    public record Source(int index, String title, String page, String section, String excerpt, String url) {
    }

    public record Answer(String question, String answer, List<Source> sources, boolean grounded) {
    }

    public Answer ask(String rawQuestion) {
        String question = rawQuestion.trim();
        if (guard.containsPatientIdentifier(question)) {
            throw ApiException.badRequest("PATIENT_IDENTIFIER",
                    "Your question contains a patient's name or MRN. Ask a general question without patient identifiers.");
        }
        if (!ingestion.isConfigured()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "ASSISTANT_NOT_CONFIGURED",
                    "The guideline assistant is not configured on this server (missing Groq API key).");
        }
        if (ingestion.state() != GuidelineIngestionService.State.READY) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "ASSISTANT_NOT_READY",
                    ingestion.state() == GuidelineIngestionService.State.INGESTING
                            ? "The guideline is still being indexed. Try again in a minute."
                            : "The guideline index is not available. Ask an administrator to re-index it.");
        }

        try {
            List<Document> docs = vectorStore.similaritySearch(SearchRequest.builder()
                    .query(question)
                    .topK(props.topK())
                    .similarityThreshold(props.similarityThreshold())
                    .build());
            if (docs == null || docs.isEmpty()) {
                return new Answer(question, "I could not find a section of the KDIGO 2024 guideline or the hospital protocol "
                        + "notes that addresses this question. Try rephrasing it with clinical terms (for example "
                        + "\"phosphate binder\" or \"PTH target\").",
                        List.of(), false);
            }

            List<Source> sources = new ArrayList<>();
            StringBuilder context = new StringBuilder();
            for (int i = 0; i < docs.size(); i++) {
                Document d = docs.get(i);
                Map<String, Object> m = d.getMetadata();
                String text = d.getText() == null ? "" : d.getText();
                String title = String.valueOf(m.getOrDefault("title", props.sourceTitle()));
                String page = String.valueOf(m.getOrDefault("page", ""));
                sources.add(new Source(i + 1, title, page, String.valueOf(m.getOrDefault("section", "")),
                        text.length() > 320 ? text.substring(0, 320) + "…" : text,
                        String.valueOf(m.getOrDefault("url", props.sourceUrl()))));
                context.append("[").append(i + 1).append("] ").append(title)
                        .append(page.isBlank() ? "" : ", page " + page).append("\n")
                        .append(text).append("\n\n");
            }

            String answer = chatClient.prompt()
                    .user("Guideline excerpts:\n\n" + context + "Question: " + question)
                    .call()
                    .content();
            return new Answer(question, stripReasoning(answer), sources, true);
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            log.warn("Assistant call failed: {}", e.getMessage());
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "ASSISTANT_UNAVAILABLE",
                    "The assistant is temporarily unavailable. Please try again.");
        }
    }

    /** Some hosted reasoning models prepend their chain of thought in think tags; only the answer is shown. */
    static String stripReasoning(String answer) {
        if (answer == null) {
            return "";
        }
        return answer.replaceAll("(?s)<think>.*?</think>", "").trim();
    }
}
