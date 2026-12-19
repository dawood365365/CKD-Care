package com.ckdcare.clinical;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * How long an earlier measurement may be reused for a new visit (FR-5).
 * Frequencies from the protocol deck slide 2: calcium, albumin and phosphate monthly,
 * iPTH every 3 months, lateral abdominal radiograph and echocardiogram yearly.
 */
public enum LabValidity {
    CHEMISTRY(30, "Calcium, albumin, phosphate (monthly)"),
    PTH(90, "iPTH (every 3 months)"),
    LAR(365, "Lateral abdominal radiograph (yearly)"),
    ECHO(365, "Echocardiogram (yearly)");

    private final int days;
    private final String label;

    LabValidity(int days, String label) {
        this.days = days;
        this.label = label;
    }

    public int days() {
        return days;
    }

    public String label() {
        return label;
    }

    /** True when a result measured on {@code measuredOn} may still be used for a visit on {@code visitDate}. */
    public boolean isValid(LocalDate measuredOn, LocalDate visitDate) {
        if (measuredOn == null || visitDate == null || measuredOn.isAfter(visitDate)) {
            return false;
        }
        return ChronoUnit.DAYS.between(measuredOn, visitDate) <= days;
    }
}
