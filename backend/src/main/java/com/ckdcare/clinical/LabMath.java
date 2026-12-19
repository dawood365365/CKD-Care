package com.ckdcare.clinical;

import com.ckdcare.clinical.ClinicalEnums.EchoResult;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Calculations and group assignment defined in the protocol deck. */
public final class LabMath {

    /** LAR (Kauppila) score above this value means vascular calcification (deck slide 3). */
    public static final double LAR_CALCIFICATION_THRESHOLD = 5.0;

    private LabMath() {
    }

    /**
     * Corrected total Ca (mg/dL) = measured Ca + 0.8 × (4 − albumin g/dL)  (deck slides 2 and 8).
     * Albumin is optional; without it the measured calcium is used unchanged.
     */
    public static double correctedCalcium(double calcium, Double albumin) {
        double corrected = albumin == null ? calcium : calcium + 0.8 * (4.0 - albumin);
        return BigDecimal.valueOf(corrected).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    /** Group 1 if LAR > 5 or echocardiogram positive (vascular calcification +), otherwise Group 2. */
    public static GroupAssessment assignGroup(double larScore, EchoResult echo) {
        boolean larPositive = larScore > LAR_CALCIFICATION_THRESHOLD;
        boolean echoPositive = echo == EchoResult.POSITIVE;
        if (larPositive || echoPositive) {
            String why = larPositive && echoPositive
                    ? "LAR score %s > 5 and echocardiogram positive".formatted(fmt(larScore))
                    : larPositive
                    ? "LAR score %s > 5".formatted(fmt(larScore))
                    : "Echocardiogram positive";
            return new GroupAssessment(1, "Group 1 – vascular calcification positive (" + why + ")");
        }
        return new GroupAssessment(2, "Group 2 – vascular calcification negative (LAR score %s ≤ 5, echocardiogram negative)"
                .formatted(fmt(larScore)));
    }

    public record GroupAssessment(int group, String reason) {
    }

    static String fmt(double v) {
        return BigDecimal.valueOf(v).stripTrailingZeros().toPlainString();
    }
}
