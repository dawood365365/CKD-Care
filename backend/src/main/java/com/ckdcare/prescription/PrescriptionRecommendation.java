package com.ckdcare.prescription;

import com.ckdcare.clinical.ClinicalEnums.TreatmentAction;
import com.ckdcare.clinical.ClinicalEnums.TreatmentTarget;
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
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Snapshot of one rule-based recommendation line, kept with the prescription for audit. */
@Entity
@Table(name = "prescription_recommendation")
@Getter
@Setter
@NoArgsConstructor
public class PrescriptionRecommendation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "prescription_id")
    private Prescription prescription;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TreatmentTarget target;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TreatmentAction action;

    @Column(nullable = false)
    private boolean applicable;

    private String note;
}
