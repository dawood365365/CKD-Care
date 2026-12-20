package com.ckdcare.visit;

import com.ckdcare.clinical.ClinicalEnums.EchoResult;
import com.ckdcare.clinical.ClinicalEnums.PthSection;
import com.ckdcare.clinical.CurrentTreatment;
import com.ckdcare.clinical.RecommendationEngine;
import com.ckdcare.prescription.Prescription;
import com.ckdcare.prescription.PrescriptionDtos.ItemDto;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class VisitDtos {

    private VisitDtos() {
    }

    /**
     * Lab entry for one visit (FR-5). Each test may carry an earlier measurement date when a still-valid
     * result is reused; when omitted the visit date is assumed.
     */
    public record VisitRequest(
            @NotNull(message = "Enter the visit date") @PastOrPresent(message = "Visit date cannot be in the future")
            LocalDate visitDate,

            @NotNull(message = "Enter iPTH")
            @DecimalMin(value = "1", message = "iPTH must be between 1 and 5000 pg/mL")
            @DecimalMax(value = "5000", message = "iPTH must be between 1 and 5000 pg/mL") Double pth,
            LocalDate pthMeasuredOn,

            @NotNull(message = "Enter calcium")
            @DecimalMin(value = "4", message = "Calcium must be between 4 and 16 mg/dL")
            @DecimalMax(value = "16", message = "Calcium must be between 4 and 16 mg/dL") Double calcium,
            @DecimalMin(value = "1", message = "Albumin must be between 1 and 6 g/dL")
            @DecimalMax(value = "6", message = "Albumin must be between 1 and 6 g/dL") Double albumin,
            @NotNull(message = "Enter phosphate")
            @DecimalMin(value = "0.5", message = "Phosphate must be between 0.5 and 15 mg/dL")
            @DecimalMax(value = "15", message = "Phosphate must be between 0.5 and 15 mg/dL") Double phosphate,
            LocalDate chemistryMeasuredOn,
            @DecimalMin(value = "0", message = "25-OH vitamin D must be between 0 and 200 ng/mL")
            @DecimalMax(value = "200", message = "25-OH vitamin D must be between 0 and 200 ng/mL") Double vitaminD25,

            @NotNull(message = "Enter the LAR score")
            @DecimalMin(value = "0", message = "LAR score must be between 0 and 24")
            @DecimalMax(value = "24", message = "LAR score must be between 0 and 24") Double larScore,
            LocalDate larMeasuredOn,
            @NotNull(message = "Choose the echocardiogram result") EchoResult echoResult,
            LocalDate echoMeasuredOn) {
    }

    public record VisitDto(Long id, Long patientId, LocalDate visitDate,
                           Double pth, LocalDate pthMeasuredOn,
                           Double calcium, Double albumin, Double phosphate, LocalDate chemistryMeasuredOn,
                           Double correctedCalcium, Double vitaminD25,
                           Double larScore, LocalDate larMeasuredOn, EchoResult echoResult, LocalDate echoMeasuredOn,
                           Integer group, PthSection pthSection, String createdBy, Instant createdAt,
                           Long prescriptionId, Prescription.Status prescriptionStatus) {

        public static VisitDto of(Visit v, Prescription p) {
            return new VisitDto(v.getId(), v.getPatient().getId(), v.getVisitDate(), v.getPth(), v.getPthMeasuredOn(),
                    v.getCalcium(), v.getAlbumin(), v.getPhosphate(), v.getChemistryMeasuredOn(), v.getCorrectedCalcium(),
                    v.getVitaminD25(), v.getLarScore(), v.getLarMeasuredOn(), v.getEchoResult(), v.getEchoMeasuredOn(),
                    v.getPatientGroup(), v.getPthSection(),
                    v.getCreatedBy() == null ? null : v.getCreatedBy().getFullName(), v.getCreatedAt(),
                    p == null ? null : p.getId(), p == null ? null : p.getStatus());
        }
    }

    /** One reusable earlier result (still within its validity window for the new visit date). */
    public record ReusableResult(String test, String label, int validDays, LocalDate measuredOn, long ageDays,
                                 Double value, Double calcium, Double albumin, Double phosphate, Double vitaminD25,
                                 EchoResult echoResult) {
    }

    public record ReusableResponse(LocalDate visitDate, LocalDate previousVisitDate, Long daysSincePreviousVisit,
                                   boolean firstVisit, List<ReusableResult> reusable, List<String> expired) {
    }

    /** Current-treatment answers for Protocol 2, editable on the review page. Null means "not taking"/unknown. */
    public record CurrentTreatmentRequest(Double cinacalcetMgPerDay, Boolean takesCalcitriol, Boolean takesVitaminDAnalog,
                                          Boolean takesCpb, Double elementalCalciumMgPerDay, Boolean takesNcpb,
                                          Double dialysateCalcium) {

        public CurrentTreatment toDomain() {
            return new CurrentTreatment(
                    cinacalcetMgPerDay == null ? 0 : cinacalcetMgPerDay,
                    Boolean.TRUE.equals(takesCalcitriol),
                    Boolean.TRUE.equals(takesVitaminDAnalog),
                    Boolean.TRUE.equals(takesCpb),
                    elementalCalciumMgPerDay == null ? 0 : elementalCalciumMgPerDay,
                    Boolean.TRUE.equals(takesNcpb),
                    dialysateCalcium,
                    "Entered by clinician on the review page");
        }
    }

    public record PatientBrief(Long id, String mrn, String fullName, Integer age, String sex) {
    }

    public record SimilarCase(PatientBrief patient, VisitDto visit, int score, int maxScore, List<String> matched,
                              List<String> unmatched, boolean sameGroup, Prescription.Status prescriptionStatus,
                              Double dialysateCalcium, List<ItemDto> medications) {
    }

    public record ReviewResponse(PatientBrief patient, VisitDto visit, VisitDto previousVisit, String groupReason,
                                 RecommendationEngine.Result recommendation, SimilarCase similarCase,
                                 int candidatesCompared, Long prescriptionId, Prescription.Status prescriptionStatus,
                                 String disclaimer) {
    }
}
