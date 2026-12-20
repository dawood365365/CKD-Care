package com.ckdcare.visit;

import com.ckdcare.clinical.ClinicalEnums.EchoResult;
import com.ckdcare.clinical.ClinicalEnums.PthSection;
import com.ckdcare.patient.Patient;
import com.ckdcare.user.AppUser;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;

/** A dated set of laboratory results for one patient, with the group and PTH section derived from it. */
@Entity
@Table(name = "visit")
@Getter
@Setter
@NoArgsConstructor
public class Visit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id")
    private Patient patient;

    @Column(name = "visit_date", nullable = false)
    private LocalDate visitDate;

    @Column(nullable = false)
    private Double pth;

    @Column(name = "pth_measured_on", nullable = false)
    private LocalDate pthMeasuredOn;

    @Column(nullable = false)
    private Double calcium;

    private Double albumin;

    @Column(nullable = false)
    private Double phosphate;

    @Column(name = "chemistry_measured_on", nullable = false)
    private LocalDate chemistryMeasuredOn;

    @Column(name = "corrected_calcium", nullable = false)
    private Double correctedCalcium;

    @Column(name = "vitamin_d25")
    private Double vitaminD25;

    @Column(name = "lar_score", nullable = false)
    private Double larScore;

    @Column(name = "lar_measured_on", nullable = false)
    private LocalDate larMeasuredOn;

    @Enumerated(EnumType.STRING)
    @Column(name = "echo_result", nullable = false)
    private EchoResult echoResult;

    @Column(name = "echo_measured_on", nullable = false)
    private LocalDate echoMeasuredOn;

    @Column(name = "patient_group", nullable = false)
    private Integer patientGroup;

    @Enumerated(EnumType.STRING)
    @Column(name = "pth_section", nullable = false)
    private PthSection pthSection;

    @Column(nullable = false)
    private boolean archived;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_id")
    private AppUser createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @PreUpdate
    void touch() {
        updatedAt = Instant.now();
    }
}
