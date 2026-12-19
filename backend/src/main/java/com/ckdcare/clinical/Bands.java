package com.ckdcare.clinical;

import com.ckdcare.clinical.ClinicalEnums.CalciumBand;
import com.ckdcare.clinical.ClinicalEnums.PhosphateBand;
import com.ckdcare.clinical.ClinicalEnums.PthSection;

/**
 * Corrected calcium and phosphate bands used by the third step of the flowchart (deck slides 9 and 10).
 *
 * <p>Boundary convention (the deck writes ranges such as "8.4 – 10.2"): a value equal to a boundary
 * belongs to the inner (normal) band, i.e. "&gt; 10.2" is HIGH and 10.2 itself is NORMAL.</p>
 */
public final class Bands {

    public static final double CALCIUM_HIGH = 10.2;
    public static final double CALCIUM_VERY_LOW = 7.5;
    public static final double PHOSPHATE_HIGH = 5.5;
    public static final double PHOSPHATE_LOW = 3.5;

    private Bands() {
    }

    public static CalciumBand calcium(int group, PthSection section, double correctedCalcium) {
        if (correctedCalcium > CALCIUM_HIGH) {
            return CalciumBand.HIGH;
        }
        if (correctedCalcium < CALCIUM_VERY_LOW) {
            return CalciumBand.VERY_LOW;
        }
        if (section == PthSection.TARGET) {
            return CalciumBand.NORMAL; // target pathway has a single 7.5 – 10.2 band
        }
        return correctedCalcium >= GroupThresholds.forGroup(group).calciumNormalLower()
                ? CalciumBand.NORMAL
                : CalciumBand.LOW;
    }

    /**
     * The target pathway labels its middle band "P 3.5 – 5.0" while its high band is "P &gt; 5.5".
     * Values between 5.0 and 5.5 are not covered by the deck; they are treated as NORMAL here
     * (consistent with the other two pathways) and flagged by {@link #phosphateGapNote}.
     */
    public static PhosphateBand phosphate(double phosphate) {
        if (phosphate > PHOSPHATE_HIGH) {
            return PhosphateBand.HIGH;
        }
        if (phosphate < PHOSPHATE_LOW) {
            return PhosphateBand.LOW;
        }
        return PhosphateBand.NORMAL;
    }

    public static String phosphateGapNote(PthSection section, double phosphate) {
        if (section == PthSection.TARGET && phosphate > 5.0 && phosphate <= PHOSPHATE_HIGH) {
            return "Phosphate is between 5.0 and 5.5 mg/dL, which the target-pathway flowchart does not cover "
                    + "(its bands are 3.5–5.0 and > 5.5). It was treated as within range – please review.";
        }
        return null;
    }

    public static String calciumLabel(int group, PthSection section, CalciumBand band) {
        String normalLower = section == PthSection.TARGET ? "7.5" : LabMath.fmt(GroupThresholds.forGroup(group).calciumNormalLower());
        return switch (band) {
            case HIGH -> "Corrected Ca > 10.2";
            case NORMAL -> "Corrected Ca " + normalLower + " – 10.2";
            case LOW -> "Corrected Ca 7.5 – " + normalLower;
            case VERY_LOW -> "Corrected Ca < 7.5";
        };
    }

    public static String phosphateLabel(PthSection section, PhosphateBand band) {
        return switch (band) {
            case HIGH -> "P > 5.5";
            case NORMAL -> section == PthSection.TARGET ? "P 3.5 – 5.0" : "P 3.5 – 5.5";
            case LOW -> "P < 3.5";
        };
    }
}
