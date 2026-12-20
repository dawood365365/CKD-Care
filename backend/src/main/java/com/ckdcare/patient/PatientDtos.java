package com.ckdcare.patient;

import com.ckdcare.clinical.ClinicalEnums.PthSection;
import com.ckdcare.prescription.Prescription;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;

public final class PatientDtos {

    private PatientDtos() {
    }

    public record PatientRequest(
            @NotBlank(message = "Enter the medical record number")
            @Size(max = 40, message = "MRN must be at most 40 characters")
            @Pattern(regexp = "^[A-Za-z0-9-]*$", message = "MRN may contain letters, numbers and dashes only")
            String mrn,
            @NotBlank(message = "Enter the patient's full name") @Size(max = 120) String fullName,
            @NotNull(message = "Enter the age") @Min(value = 0, message = "Age cannot be negative")
            @Max(value = 120, message = "Age must be 120 or less") Integer age,
            @NotNull(message = "Choose the recorded sex") Patient.Sex sex,
            Patient.CarePathway carePathway) {
    }

    /** Latest clinical state shown in lists and on the patient page. */
    public record LatestVisit(Long visitId, LocalDate visitDate, Integer group, PthSection pthSection,
                              Prescription.Status prescriptionStatus) {
    }

    public record PatientSummary(Long id, String mrn, String fullName, Integer age, Patient.Sex sex,
                                 Patient.CarePathway carePathway, boolean archived, LatestVisit latestVisit) {
    }

    public record PatientDetail(Long id, String mrn, String fullName, Integer age, Patient.Sex sex,
                                Patient.CarePathway carePathway, boolean archived, Instant createdAt,
                                String createdBy, int visitCount, LatestVisit latestVisit) {
    }
}
