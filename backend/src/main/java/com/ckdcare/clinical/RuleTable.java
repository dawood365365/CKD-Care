package com.ckdcare.clinical;

import com.ckdcare.clinical.ClinicalEnums.CalciumBand;
import com.ckdcare.clinical.ClinicalEnums.PhosphateBand;
import com.ckdcare.clinical.ClinicalEnums.PthSection;
import com.ckdcare.clinical.ClinicalEnums.TreatmentAction;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import static com.ckdcare.clinical.ClinicalEnums.CalciumBand.HIGH;
import static com.ckdcare.clinical.ClinicalEnums.CalciumBand.LOW;
import static com.ckdcare.clinical.ClinicalEnums.CalciumBand.NORMAL;
import static com.ckdcare.clinical.ClinicalEnums.CalciumBand.VERY_LOW;
import static com.ckdcare.clinical.ClinicalEnums.TreatmentAction.DECREASE;
import static com.ckdcare.clinical.ClinicalEnums.TreatmentAction.INCREASE_BY_0_25;
import static com.ckdcare.clinical.ClinicalEnums.TreatmentAction.MAINTAIN;
import static com.ckdcare.clinical.ClinicalEnums.TreatmentAction.REDUCE_BY_0_25;
import static com.ckdcare.clinical.ClinicalEnums.TreatmentAction.START_OR_INCREASE;
import static com.ckdcare.clinical.ClinicalEnums.TreatmentAction.STOP;
import static com.ckdcare.clinical.ClinicalEnums.TreatmentAction.SWITCH_TO_CALCITRIOL;

/**
 * The complete Protocol 1 recommendation table – the single place where the flowchart rules live.
 *
 * <p>Transcribed from CKD DOCS/Recommendations.pptx. Each flowchart slide highlights one path
 * (PTH section → corrected calcium band → phosphate band) and the following slide highlights the
 * recommended action for every drug in blue. The slide number of the recommendation slide is kept
 * on every row so each rule can be traced back to its source. The same table applies to both groups;
 * only the thresholds used to reach a row differ ({@link GroupThresholds}).</p>
 *
 * <p>Items that are highlighted on every slide (25-OH vitamin D supplementation, parathyroid work-up)
 * are conditional on their own questions and are handled in {@link RecommendationEngine}; the diet
 * advice follows the phosphate band.</p>
 */
public final class RuleTable {

    /** Cinacalcet dose variant – only the HIGH section with normal calcium distinguishes it (slides 18–25). */
    public enum CinacalcetVariant { ANY, BELOW_100_MG, AT_LEAST_100_MG }

    public record Key(PthSection section, CalciumBand calcium, PhosphateBand phosphate, CinacalcetVariant variant) {
    }

    public record Row(
            String id,
            int sourceSlide,
            TreatmentAction cinacalcet,
            TreatmentAction calcitriol,
            TreatmentAction vitaminDAnalog,
            TreatmentAction cpb,
            TreatmentAction ncpb,
            TreatmentAction dialysateCalcium) {
    }

    private static final Map<Key, Row> ROWS;

    static {
        Map<Key, Row> m = new LinkedHashMap<>();
        PthSection H = PthSection.HIGH;
        PthSection T = PthSection.TARGET;
        PthSection L = PthSection.LOW;
        PhosphateBand pH = PhosphateBand.HIGH;
        PhosphateBand pN = PhosphateBand.NORMAL;
        PhosphateBand pL = PhosphateBand.LOW;
        CinacalcetVariant any = CinacalcetVariant.ANY;
        CinacalcetVariant lt100 = CinacalcetVariant.BELOW_100_MG;
        CinacalcetVariant ge100 = CinacalcetVariant.AT_LEAST_100_MG;

        // ── HIGH iPTH section (high-turnover) ─────────────────────────── cinacalcet  calcitriol  vitD analog  CPB  NCPB  dialysate Ca
        put(m, H, HIGH, pH, any, 12, START_OR_INCREASE, STOP, STOP, STOP, START_OR_INCREASE, REDUCE_BY_0_25);
        put(m, H, HIGH, pN, any, 14, START_OR_INCREASE, STOP, STOP, STOP, MAINTAIN, REDUCE_BY_0_25);
        put(m, H, HIGH, pL, any, 16, START_OR_INCREASE, STOP, STOP, STOP, DECREASE, REDUCE_BY_0_25);

        put(m, H, NORMAL, pH, lt100, 18, START_OR_INCREASE, MAINTAIN, MAINTAIN, MAINTAIN, START_OR_INCREASE, MAINTAIN);
        put(m, H, NORMAL, pH, ge100, 19, MAINTAIN, MAINTAIN, START_OR_INCREASE, MAINTAIN, START_OR_INCREASE, MAINTAIN);
        put(m, H, NORMAL, pN, lt100, 21, START_OR_INCREASE, MAINTAIN, MAINTAIN, MAINTAIN, MAINTAIN, MAINTAIN);
        put(m, H, NORMAL, pN, ge100, 22, MAINTAIN, MAINTAIN, START_OR_INCREASE, MAINTAIN, MAINTAIN, MAINTAIN);
        put(m, H, NORMAL, pL, lt100, 24, START_OR_INCREASE, MAINTAIN, MAINTAIN, DECREASE, DECREASE, MAINTAIN);
        put(m, H, NORMAL, pL, ge100, 25, MAINTAIN, MAINTAIN, START_OR_INCREASE, DECREASE, DECREASE, MAINTAIN);

        put(m, H, LOW, pH, any, 27, MAINTAIN, START_OR_INCREASE, START_OR_INCREASE, MAINTAIN, START_OR_INCREASE, MAINTAIN);
        put(m, H, LOW, pN, any, 29, MAINTAIN, START_OR_INCREASE, START_OR_INCREASE, MAINTAIN, MAINTAIN, MAINTAIN);
        put(m, H, LOW, pL, any, 31, MAINTAIN, START_OR_INCREASE, START_OR_INCREASE, DECREASE, DECREASE, MAINTAIN);

        put(m, H, VERY_LOW, pH, any, 33, DECREASE, START_OR_INCREASE, SWITCH_TO_CALCITRIOL, START_OR_INCREASE, MAINTAIN, INCREASE_BY_0_25);
        put(m, H, VERY_LOW, pN, any, 35, DECREASE, START_OR_INCREASE, SWITCH_TO_CALCITRIOL, START_OR_INCREASE, MAINTAIN, INCREASE_BY_0_25);
        put(m, H, VERY_LOW, pL, any, 37, DECREASE, START_OR_INCREASE, SWITCH_TO_CALCITRIOL, START_OR_INCREASE, DECREASE, INCREASE_BY_0_25);

        // ── TARGET iPTH section (3 calcium bands) ────────────────────────
        put(m, T, HIGH, pH, any, 39, MAINTAIN, STOP, STOP, STOP, START_OR_INCREASE, REDUCE_BY_0_25);
        put(m, T, HIGH, pN, any, 41, MAINTAIN, STOP, STOP, STOP, MAINTAIN, REDUCE_BY_0_25);
        put(m, T, HIGH, pL, any, 43, MAINTAIN, STOP, STOP, STOP, DECREASE, REDUCE_BY_0_25);

        put(m, T, NORMAL, pH, any, 45, MAINTAIN, MAINTAIN, MAINTAIN, MAINTAIN, START_OR_INCREASE, MAINTAIN);
        put(m, T, NORMAL, pN, any, 47, MAINTAIN, MAINTAIN, MAINTAIN, MAINTAIN, MAINTAIN, MAINTAIN);
        put(m, T, NORMAL, pL, any, 49, MAINTAIN, MAINTAIN, MAINTAIN, DECREASE, DECREASE, MAINTAIN);

        put(m, T, VERY_LOW, pH, any, 51, MAINTAIN, MAINTAIN, MAINTAIN, START_OR_INCREASE, START_OR_INCREASE, INCREASE_BY_0_25);
        put(m, T, VERY_LOW, pN, any, 53, MAINTAIN, MAINTAIN, MAINTAIN, START_OR_INCREASE, MAINTAIN, INCREASE_BY_0_25);
        put(m, T, VERY_LOW, pL, any, 55, MAINTAIN, MAINTAIN, MAINTAIN, START_OR_INCREASE, DECREASE, INCREASE_BY_0_25);

        // ── LOW iPTH section (low-turnover) ──────────────────────────────
        put(m, L, HIGH, pH, any, 57, DECREASE, STOP, STOP, STOP, START_OR_INCREASE, REDUCE_BY_0_25);
        put(m, L, HIGH, pN, any, 59, DECREASE, STOP, STOP, STOP, MAINTAIN, REDUCE_BY_0_25);
        put(m, L, HIGH, pL, any, 61, DECREASE, STOP, STOP, STOP, DECREASE, REDUCE_BY_0_25);

        put(m, L, NORMAL, pH, any, 63, DECREASE, DECREASE, DECREASE, STOP, START_OR_INCREASE, MAINTAIN);
        put(m, L, NORMAL, pN, any, 65, DECREASE, DECREASE, DECREASE, STOP, MAINTAIN, MAINTAIN);
        put(m, L, NORMAL, pL, any, 67, DECREASE, DECREASE, DECREASE, STOP, DECREASE, MAINTAIN);

        put(m, L, LOW, pH, any, 69, DECREASE, DECREASE, DECREASE, DECREASE, START_OR_INCREASE, MAINTAIN);
        put(m, L, LOW, pN, any, 71, DECREASE, DECREASE, DECREASE, DECREASE, MAINTAIN, MAINTAIN);
        put(m, L, LOW, pL, any, 73, DECREASE, DECREASE, DECREASE, DECREASE, DECREASE, MAINTAIN);

        put(m, L, VERY_LOW, pH, any, 75, DECREASE, DECREASE, DECREASE, START_OR_INCREASE, START_OR_INCREASE, INCREASE_BY_0_25);
        put(m, L, VERY_LOW, pN, any, 77, DECREASE, DECREASE, DECREASE, START_OR_INCREASE, MAINTAIN, INCREASE_BY_0_25);
        // Slide 79 differs from slides 75/77 (maintain instead of decrease for cinacalcet/calcitriol/analogs).
        // Transcribed as drawn; flagged for clinical review in docs/RULES.md.
        put(m, L, VERY_LOW, pL, any, 79, MAINTAIN, MAINTAIN, MAINTAIN, START_OR_INCREASE, DECREASE, INCREASE_BY_0_25);

        ROWS = Collections.unmodifiableMap(m);
    }

    private RuleTable() {
    }

    private static void put(Map<Key, Row> m, PthSection s, CalciumBand c, PhosphateBand p, CinacalcetVariant v, int slide,
                            TreatmentAction cin, TreatmentAction calcitriol, TreatmentAction vitD,
                            TreatmentAction cpb, TreatmentAction ncpb, TreatmentAction dialysate) {
        String id = "%s-CA_%s-P_%s%s".formatted(s, c, p, v == CinacalcetVariant.ANY ? "" : "-" + v);
        Row previous = m.put(new Key(s, c, p, v), new Row(id, slide, cin, calcitriol, vitD, cpb, ncpb, dialysate));
        if (previous != null) {
            throw new IllegalStateException("Duplicate rule " + id);
        }
    }

    public static boolean usesCinacalcetVariant(PthSection section, CalciumBand calcium) {
        return section == PthSection.HIGH && calcium == CalciumBand.NORMAL;
    }

    public static Row lookup(PthSection section, CalciumBand calcium, PhosphateBand phosphate, boolean cinacalcetAtLeast100) {
        CinacalcetVariant variant = usesCinacalcetVariant(section, calcium)
                ? (cinacalcetAtLeast100 ? CinacalcetVariant.AT_LEAST_100_MG : CinacalcetVariant.BELOW_100_MG)
                : CinacalcetVariant.ANY;
        Row row = ROWS.get(new Key(section, calcium, phosphate, variant));
        if (row == null) {
            throw new IllegalStateException("No protocol rule for %s / %s / %s / %s".formatted(section, calcium, phosphate, variant));
        }
        return row;
    }

    public static Map<Key, Row> all() {
        return ROWS;
    }
}
