package com.ckdcare.clinical;

/**
 * What the patient is currently taking – the answers to the Protocol 2 questions (deck slide 7).
 * Normally derived from the last approved prescription; the clinician may override it on the review page.
 */
public record CurrentTreatment(
        double cinacalcetMgPerDay,
        boolean takesCalcitriol,
        boolean takesVitaminDAnalog,
        boolean takesCpb,
        double elementalCalciumMgPerDay,
        boolean takesNcpb,
        Double dialysateCalcium,
        String source) {

    public static CurrentTreatment none(String source) {
        return new CurrentTreatment(0, false, false, false, 0, false, null, source);
    }

    public boolean takesCinacalcet() {
        return cinacalcetMgPerDay > 0;
    }

    public CurrentTreatment withSource(String newSource) {
        return new CurrentTreatment(cinacalcetMgPerDay, takesCalcitriol, takesVitaminDAnalog, takesCpb,
                elementalCalciumMgPerDay, takesNcpb, dialysateCalcium, newSource);
    }
}
