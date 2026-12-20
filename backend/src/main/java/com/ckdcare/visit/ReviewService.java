package com.ckdcare.visit;

import com.ckdcare.clinical.CurrentTreatment;
import com.ckdcare.clinical.LabMath;
import com.ckdcare.clinical.RecommendationEngine;
import com.ckdcare.clinical.SimilarityScorer;
import com.ckdcare.patient.Patient;
import com.ckdcare.prescription.CurrentTreatmentResolver;
import com.ckdcare.prescription.Prescription;
import com.ckdcare.prescription.PrescriptionDtos;
import com.ckdcare.prescription.PrescriptionRepository;
import com.ckdcare.visit.VisitDtos.PatientBrief;
import com.ckdcare.visit.VisitDtos.ReviewResponse;
import com.ckdcare.visit.VisitDtos.SimilarCase;
import com.ckdcare.visit.VisitDtos.VisitDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Builds the recommendation review page for one visit: assessment, rule-based recommendation and similar case. */
@Service
public class ReviewService {

    public static final String DISCLAIMER = "Training and decision support only. Suggestions follow the hospital CKD-MBD "
            + "protocol and must be checked by the treating doctor; the final prescription is the clinician's decision.";

    /** Number of distinct PTH measurements averaged for the "iPTH on average > 500" question. */
    static final int AVERAGE_PTH_WINDOW = 3;

    private final VisitService visitService;
    private final VisitRepository visits;
    private final PrescriptionRepository prescriptions;
    private final CurrentTreatmentResolver treatmentResolver;

    public ReviewService(VisitService visitService, VisitRepository visits, PrescriptionRepository prescriptions,
                         CurrentTreatmentResolver treatmentResolver) {
        this.visitService = visitService;
        this.visits = visits;
        this.prescriptions = prescriptions;
        this.treatmentResolver = treatmentResolver;
    }

    @Transactional(readOnly = true)
    public ReviewResponse review(Long visitId, CurrentTreatment override) {
        Visit visit = visitService.active(visitId);
        Patient patient = visit.getPatient();
        RecommendationEngine.Result recommendation = recommend(visit, override);

        Visit previous = visits.findPreviousVisit(patient.getId(), visit.getVisitDate()).orElse(null);
        List<Visit> candidates = visits.findSimilarityCandidates(patient.getId());
        Prescription own = prescriptions.findByVisitId(visitId).orElse(null);

        return new ReviewResponse(
                brief(patient),
                VisitDto.of(visit, own),
                previous == null ? null : VisitDto.of(previous, prescriptions.findByVisitId(previous.getId()).orElse(null)),
                LabMath.assignGroup(visit.getLarScore(), visit.getEchoResult()).reason(),
                recommendation,
                mostSimilar(visit, candidates),
                candidates.size(),
                own == null ? null : own.getId(),
                own == null ? null : own.getStatus(),
                DISCLAIMER);
    }

    /** Runs the rule engine for a visit (also used to snapshot the recommendation into a prescription). */
    @Transactional(readOnly = true)
    public RecommendationEngine.Result recommend(Visit visit, CurrentTreatment override) {
        Long patientId = visit.getPatient().getId();
        CurrentTreatment current = override != null ? override : treatmentResolver.forVisit(patientId, visit.getVisitDate());
        Double previousPth = visitService.previousPth(patientId, visit.getPthMeasuredOn(), visit.getId());

        // distinct PTH measurements up to this one, newest first
        List<Visit> pthHistory = visits.findHistory(patientId).stream()
                .filter(v -> !v.getPthMeasuredOn().isAfter(visit.getPthMeasuredOn()))
                .collect(Collectors.toMap(Visit::getPthMeasuredOn, Function.identity(), (a, b) -> a))
                .values().stream()
                .sorted(Comparator.comparing(Visit::getPthMeasuredOn).reversed())
                .limit(AVERAGE_PTH_WINDOW)
                .toList();
        Double averagePth = pthHistory.size() < 2 ? null
                : pthHistory.stream().mapToDouble(Visit::getPth).average().orElse(0);

        return RecommendationEngine.recommend(new RecommendationEngine.Input(
                visit.getPatientGroup(), visit.getPth(), previousPth, visit.getCorrectedCalcium(), visit.getPhosphate(),
                visit.getVitaminD25(), averagePth, pthHistory.size(), current));
    }

    /**
     * FR-8: the most similar visit of another patient. Ranking: score (0–6), same group first,
     * cases with an approved prescription first (their medication is shown), then closest raw values.
     */
    private SimilarCase mostSimilar(Visit visit, List<Visit> candidates) {
        if (candidates.isEmpty()) {
            return null;
        }
        Map<Long, Prescription> rx = prescriptions.findByVisitIdIn(candidates.stream().map(Visit::getId).toList()).stream()
                .collect(Collectors.toMap(p -> p.getVisit().getId(), Function.identity()));
        SimilarityScorer.Profile current = profile(visit);
        int group = visit.getPatientGroup();

        record Ranked(Visit visit, SimilarityScorer.Score score, boolean sameGroup, boolean approved) {
        }
        Ranked best = candidates.stream()
                .map(c -> {
                    Prescription p = rx.get(c.getId());
                    return new Ranked(c, SimilarityScorer.score(group, current, profile(c)),
                            c.getPatientGroup() == group, p != null && p.getStatus() == Prescription.Status.APPROVED);
                })
                .min(Comparator.comparingInt((Ranked r) -> -r.score().score())
                        .thenComparing(r -> !r.sameGroup())
                        .thenComparing(r -> !r.approved())
                        .thenComparingDouble(r -> r.score().distance()))
                .orElseThrow();

        Prescription p = rx.get(best.visit().getId());
        return new SimilarCase(brief(best.visit().getPatient()), VisitDto.of(best.visit(), p), best.score().score(), 6,
                best.score().matched(), best.score().unmatched(), best.sameGroup(),
                p == null ? null : p.getStatus(),
                p == null ? null : p.getDialysateCalcium(),
                p == null ? List.of() : p.getItems().stream().map(PrescriptionDtos::item).toList());
    }

    private static SimilarityScorer.Profile profile(Visit v) {
        return new SimilarityScorer.Profile(v.getLarScore(), v.getEchoResult(), v.getPth(), v.getCorrectedCalcium(),
                v.getPhosphate(), v.getAlbumin());
    }

    private static PatientBrief brief(Patient p) {
        return new PatientBrief(p.getId(), p.getMrn(), p.getFullName(), p.getAge(), p.getSex().name());
    }
}
