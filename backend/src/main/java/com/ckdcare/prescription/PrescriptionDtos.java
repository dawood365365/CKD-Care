package com.ckdcare.prescription;

import com.ckdcare.clinical.ClinicalEnums.TreatmentAction;
import com.ckdcare.clinical.ClinicalEnums.TreatmentTarget;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class PrescriptionDtos {

    private PrescriptionDtos() {
    }

    public record ItemRequest(
            @NotNull(message = "Choose a medication") Long drugId,
            @NotNull(message = "Enter a dose") @DecimalMin(value = "0", message = "Dose cannot be negative")
            @DecimalMax(value = "100000", message = "Dose is too large") Double dose,
            @NotNull(message = "Choose how often") PrescriptionItem.Frequency frequency,
            @Size(max = 20) String unit) {
    }

    public record PrescriptionRequest(
            @NotNull @Size(max = 20, message = "At most 20 medications") List<@Valid ItemRequest> items,
            @DecimalMin(value = "1.0", message = "Dialysate calcium must be 1.0–2.0 mmol/L")
            @DecimalMax(value = "2.0", message = "Dialysate calcium must be 1.0–2.0 mmol/L") Double dialysateCalcium,
            @Size(max = 2000) String clinicianNote,
            Long version) {
    }

    public record ReturnRequest(@NotBlank(message = "Explain what needs to change") @Size(max = 2000) String note) {
    }

    public record ItemDto(Long id, Long drugId, String drugCode, String drugName, Drug.DrugClass drugClass, Double dose,
                          String unit, PrescriptionItem.Frequency frequency, String frequencyLabel, Double dailyEquivalent) {
    }

    public record RecommendationLineDto(TreatmentTarget target, String targetLabel, TreatmentAction action, boolean applicable,
                                        String note) {
    }

    public record PrescriptionDto(Long id, Long visitId, Long patientId, String patientMrn, String patientName,
                                  LocalDate visitDate, Prescription.Status status, Double dialysateCalcium,
                                  String clinicianNote, String returnNote, Long authorId, String authorName,
                                  String approverName, Instant createdAt, Instant updatedAt, Instant submittedAt,
                                  Instant approvedAt, Long version, List<ItemDto> items,
                                  List<RecommendationLineDto> recommendations, double elementalCalciumMgPerDay) {
    }

    public record QueueEntry(Long id, Prescription.Status status, Long visitId, Long patientId, String patientMrn,
                             String patientName, LocalDate visitDate, String authorName, Instant updatedAt,
                             Instant submittedAt, String returnNote) {
    }

    public record DrugDto(Long id, String code, String name, Drug.DrugClass drugClass, String defaultUnit,
                          Double elementalCalciumFraction) {
    }

    public record FrequencyOption(PrescriptionItem.Frequency code, String label) {
    }

    // ── mapping ─────────────────────────────────────────────────────────

    public static ItemDto item(PrescriptionItem i) {
        Drug d = i.getDrug();
        return new ItemDto(i.getId(), d.getId(), d.getCode(), d.getName(), d.getDrugClass(), i.getDose(), i.getUnit(),
                i.getFrequency(), i.getFrequency().label(), i.getDailyEquivalent());
    }

    public static PrescriptionDto dto(Prescription p) {
        var v = p.getVisit();
        var pt = v.getPatient();
        return new PrescriptionDto(p.getId(), v.getId(), pt.getId(), pt.getMrn(), pt.getFullName(), v.getVisitDate(),
                p.getStatus(), p.getDialysateCalcium(), p.getClinicianNote(), p.getReturnNote(),
                p.getAuthor().getId(), p.getAuthor().getFullName(),
                p.getApprover() == null ? null : p.getApprover().getFullName(),
                p.getCreatedAt(), p.getUpdatedAt(), p.getSubmittedAt(), p.getApprovedAt(), p.getVersion(),
                p.getItems().stream().map(PrescriptionDtos::item).toList(),
                p.getRecommendations().stream().map(r -> new RecommendationLineDto(r.getTarget(), r.getTarget().label(),
                        r.getAction(), r.isApplicable(), r.getNote())).toList(),
                elementalCalcium(p.getItems()));
    }

    public static QueueEntry queueEntry(Prescription p) {
        var v = p.getVisit();
        var pt = v.getPatient();
        return new QueueEntry(p.getId(), p.getStatus(), v.getId(), pt.getId(), pt.getMrn(), pt.getFullName(),
                v.getVisitDate(), p.getAuthor().getFullName(), p.getUpdatedAt(), p.getSubmittedAt(), p.getReturnNote());
    }

    public static DrugDto drug(Drug d) {
        return new DrugDto(d.getId(), d.getCode(), d.getName(), d.getDrugClass(), d.getDefaultUnit(),
                d.getElementalCalciumFraction());
    }

    /** Elemental calcium mg/day from calcium-based binders (deck slide 8: carbonate 40 %, acetate 25 %). */
    public static double elementalCalcium(List<PrescriptionItem> items) {
        return items.stream()
                .filter(i -> i.getDrug().getElementalCalciumFraction() != null && "mg".equalsIgnoreCase(i.getUnit()))
                .mapToDouble(i -> i.getDailyEquivalent() * i.getDrug().getElementalCalciumFraction())
                .sum();
    }
}
