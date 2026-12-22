package com.ckdcare.assistant;

import com.ckdcare.patient.PatientRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Keeps patient identifiers away from the hosted language model (A2 privacy boundary): a question that
 * contains a registered MRN or a registered patient's full name is rejected before anything is sent.
 */
@Component
public class IdentifierGuard {

    private static final Pattern TOKEN_SPLIT = Pattern.compile("[^\\p{L}\\p{N}-]+");

    private final PatientRepository patients;

    public IdentifierGuard(PatientRepository patients) {
        this.patients = patients;
    }

    @Transactional(readOnly = true)
    public boolean containsPatientIdentifier(String question) {
        String lower = question.toLowerCase(Locale.ROOT);
        // Set.of rejects duplicates, and questions repeat words ("is", "the"): collect instead.
        Set<String> tokens = Arrays.stream(TOKEN_SPLIT.split(lower)).filter(t -> !t.isEmpty()).collect(Collectors.toSet());
        Set<String> mrns = patients.findAllMrns().stream().map(m -> m.toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
        if (tokens.stream().anyMatch(mrns::contains)) {
            return true;
        }
        String normalized = " " + String.join(" ", TOKEN_SPLIT.split(lower)) + " ";
        return patients.findAllNames().stream()
                .map(n -> " " + String.join(" ", TOKEN_SPLIT.split(n.toLowerCase(Locale.ROOT))).trim() + " ")
                .filter(n -> n.trim().length() >= 4)
                .anyMatch(normalized::contains);
    }
}
