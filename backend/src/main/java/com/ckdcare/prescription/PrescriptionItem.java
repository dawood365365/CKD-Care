package com.ckdcare.prescription;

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

@Entity
@Table(name = "prescription_item")
@Getter
@Setter
@NoArgsConstructor
public class PrescriptionItem {

    /** Dosing frequency; {@code perDay} converts a single dose into an average daily amount. */
    public enum Frequency {
        ONCE_DAILY("Once daily", 1),
        TWICE_DAILY("Twice daily", 2),
        THREE_TIMES_DAILY("Three times daily (with meals)", 3),
        THREE_TIMES_WEEKLY("Three times weekly (dialysis days)", 3.0 / 7),
        ONCE_WEEKLY("Once weekly", 1.0 / 7),
        ONCE_MONTHLY("Once monthly", 1.0 / 30);

        private final String label;
        private final double perDay;

        Frequency(String label, double perDay) {
            this.label = label;
            this.perDay = perDay;
        }

        public String label() {
            return label;
        }

        public double perDay() {
            return perDay;
        }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "prescription_id")
    private Prescription prescription;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "drug_id")
    private Drug drug;

    @Column(nullable = false)
    private Double dose;

    @Column(nullable = false)
    private String unit;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Frequency frequency;

    @Column(name = "daily_equivalent", nullable = false)
    private Double dailyEquivalent;
}
