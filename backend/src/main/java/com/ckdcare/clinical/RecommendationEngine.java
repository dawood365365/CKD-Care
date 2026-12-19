package com.ckdcare.clinical;

import com.ckdcare.clinical.ClinicalEnums.CalciumBand;
import com.ckdcare.clinical.ClinicalEnums.PhosphateBand;
import com.ckdcare.clinical.ClinicalEnums.PthSection;
import com.ckdcare.clinical.ClinicalEnums.TreatmentAction;
import com.ckdcare.clinical.ClinicalEnums.TreatmentTarget;
import com.ckdcare.clinical.PthClassifier.PthAssessment;

import java.util.ArrayList;
import java.util.List;

import static com.ckdcare.clinical.LabMath.fmt;

/**
 * Produces the rule-based recommendation for one visit:
 * Protocol 1 (PTH section → calcium band → phosphate band → {@link RuleTable}) followed by the
 * Protocol 2 refinements from deck slide 7 and the conditional advice items from slide 6.
 *
 * <p>Pure function – no Spring, no database – so every path can be unit-tested.</p>
 */
public final class RecommendationEngine {

    public static final double CINACALCET_MAX_STEP_MG = 100;
    public static final double ELEMENTAL_CALCIUM_LIMIT_MG = 1500;
    public static final double DIALYSATE_CALCIUM_PIVOT = 1.5;
    public static final double VITAMIN_D25_DEFICIENT = 30;
    public static final double AVERAGE_PTH_WORKUP = 500;

    private RecommendationEngine() {
    }

    public record Input(
            int group,
            double pth,
            Double previousPth,
            double correctedCalcium,
            double phosphate,
            Double vitaminD25,
            Double averagePth,
            int averagePthCount,
            CurrentTreatment current) {
    }

    public record Item(TreatmentTarget target, String targetLabel, TreatmentAction action, String actionLabel,
                       boolean applicable, String note) {
    }

    public record Advice(String code, String text, String reason) {
    }

    public record Result(
            int group,
            PthSection pthSection,
            String pthSectionLabel,
            String pthReason,
            CalciumBand calciumBand,
            String calciumBandLabel,
            PhosphateBand phosphateBand,
            String phosphateBandLabel,
            String ruleId,
            int sourceSlide,
            List<Item> items,
            List<Advice> advice,
            List<String> notes,
            CurrentTreatment currentTreatment) {
    }

    public static Result recommend(Input in) {
        CurrentTreatment cur = in.current() == null ? CurrentTreatment.none("Not provided") : in.current();
        PthAssessment pth = PthClassifier.classify(in.group(), in.pth(), in.previousPth());
        CalciumBand ca = Bands.calcium(in.group(), pth.section(), in.correctedCalcium());
        PhosphateBand p = Bands.phosphate(in.phosphate());
        RuleTable.Row row = RuleTable.lookup(pth.section(), ca, p, cur.cinacalcetMgPerDay() >= CINACALCET_MAX_STEP_MG);

        List<String> notes = new ArrayList<>();
        String gap = Bands.phosphateGapNote(pth.section(), in.phosphate());
        if (gap != null) {
            notes.add(gap);
        }
        if (row.sourceSlide() == 79) {
            notes.add("This rule (deck slide 79) differs from the neighbouring low-PTH rules; it is applied as drawn and should be confirmed by the attending.");
        }
        if (RuleTable.usesCinacalcetVariant(pth.section(), ca)) {
            notes.add(cur.cinacalcetMgPerDay() >= CINACALCET_MAX_STEP_MG
                    ? "Cinacalcet already ≥ 100 mg/day: calcitriol or vitamin D analogs are recommended instead of further cinacalcet (Protocol 2)."
                    : "Cinacalcet below 100 mg/day, so further cinacalcet titration is recommended (Protocol 2).");
        }

        List<Item> items = new ArrayList<>();
        items.add(drugItem(TreatmentTarget.CINACALCET, row.cinacalcet(), cur.takesCinacalcet(), null));
        items.add(drugItem(TreatmentTarget.CALCITRIOL, row.calcitriol(), cur.takesCalcitriol(), null));
        items.add(drugItem(TreatmentTarget.VITAMIN_D_ANALOG, row.vitaminDAnalog(), cur.takesVitaminDAnalog(), null));
        items.add(cpbItem(row.cpb(), cur));
        items.add(drugItem(TreatmentTarget.NCPB, row.ncpb(), cur.takesNcpb(), null));
        items.add(dialysateItem(row.dialysateCalcium(), cur));

        List<Advice> advice = new ArrayList<>();
        if (in.vitaminD25() == null) {
            advice.add(new Advice("CHECK_VITAMIN_D25", "Check 25-hydroxyvitamin D",
                    "Not recorded – supplementation is advised when it is below 30 ng/mL"));
        } else if (in.vitaminD25() < VITAMIN_D25_DEFICIENT) {
            advice.add(new Advice("NUTRITIONAL_VITAMIN_D", "Administer ergocalciferol or cholecalciferol",
                    "25-hydroxyvitamin D %s ng/mL < 30".formatted(fmt(in.vitaminD25()))));
        }
        if (in.averagePth() != null && in.averagePth() > AVERAGE_PTH_WORKUP) {
            advice.add(new Advice("PARATHYROID_WORKUP", "Workup for parathyroid gland",
                    "Average iPTH of the last %d measurements is %s pg/mL (> 500)"
                            .formatted(in.averagePthCount(), fmt(Math.round(in.averagePth())))));
        }
        if (p == PhosphateBand.HIGH) {
            advice.add(new Advice("DIET_PHOSPHATE", "Assess the dietary phosphate intake",
                    "Phosphate %s mg/dL > 5.5".formatted(fmt(in.phosphate()))));
        } else if (p == PhosphateBand.LOW) {
            advice.add(new Advice("NUTRITION", "Consider the nutritional status",
                    "Phosphate %s mg/dL < 3.5".formatted(fmt(in.phosphate()))));
        }

        return new Result(in.group(), pth.section(), pth.section().label(), pth.reason(),
                ca, Bands.calciumLabel(in.group(), pth.section(), ca),
                p, Bands.phosphateLabel(pth.section(), p),
                row.id(), row.sourceSlide(), List.copyOf(items), List.copyOf(advice), List.copyOf(notes), cur);
    }

    private static Item drugItem(TreatmentTarget target, TreatmentAction action, boolean taking, String extraNote) {
        boolean needsCurrentUse = action == TreatmentAction.MAINTAIN || action == TreatmentAction.DECREASE
                || action == TreatmentAction.STOP || action == TreatmentAction.SWITCH_TO_CALCITRIOL;
        boolean applicable = taking || !needsCurrentUse;
        String note = extraNote;
        if (!applicable) {
            note = action == TreatmentAction.SWITCH_TO_CALCITRIOL
                    ? "Not on a vitamin D analog – nothing to switch"
                    : "Not currently taking – do not start";
        }
        return new Item(target, target.label(), action, actionLabel(target, action), applicable, note);
    }

    private static Item cpbItem(TreatmentAction action, CurrentTreatment cur) {
        if (action == TreatmentAction.START_OR_INCREASE && cur.elementalCalciumMgPerDay() > ELEMENTAL_CALCIUM_LIMIT_MG) {
            Item maintained = drugItem(TreatmentTarget.CPB, TreatmentAction.MAINTAIN, cur.takesCpb(), null);
            return new Item(maintained.target(), maintained.targetLabel(), maintained.action(), maintained.actionLabel(),
                    maintained.applicable(),
                    "\"Start or increase CPB\" withheld: elemental calcium %s mg/day exceeds 1500 mg/day (Protocol 2)"
                            .formatted(fmt(Math.round(cur.elementalCalciumMgPerDay()))));
        }
        return drugItem(TreatmentTarget.CPB, action, cur.takesCpb(), null);
    }

    private static Item dialysateItem(TreatmentAction action, CurrentTreatment cur) {
        TreatmentTarget t = TreatmentTarget.DIALYSATE_CALCIUM;
        if (action == TreatmentAction.MAINTAIN) {
            return new Item(t, t.label(), action, actionLabel(t, action), true, null);
        }
        Double dialysate = cur.dialysateCalcium();
        if (dialysate == null) {
            return new Item(t, t.label(), action, actionLabel(t, action), false,
                    "Enter the current dialysate calcium concentration to evaluate this step");
        }
        List<String> unmet = new ArrayList<>();
        if (action == TreatmentAction.INCREASE_BY_0_25) {
            if (dialysate >= DIALYSATE_CALCIUM_PIVOT) unmet.add("dialysate Ca is already ≥ 1.5 mmol/L");
            if (!cur.takesCpb()) unmet.add("patient is not taking a CPB");
            if (cur.takesCinacalcet()) unmet.add("patient is taking cinacalcet");
        } else if (action == TreatmentAction.REDUCE_BY_0_25) {
            if (dialysate < DIALYSATE_CALCIUM_PIVOT) unmet.add("dialysate Ca is below 1.5 mmol/L");
            if (cur.takesCpb()) unmet.add("patient is taking a CPB");
            if (cur.takesCalcitriol() || cur.takesVitaminDAnalog()) unmet.add("patient is taking calcitriol or a vitamin D analog");
        }
        if (unmet.isEmpty()) {
            return new Item(t, t.label(), action, actionLabel(t, action), true,
                    "Current %s mmol/L → %s mmol/L".formatted(fmt(dialysate),
                            fmt(dialysate + (action == TreatmentAction.INCREASE_BY_0_25 ? 0.25 : -0.25))));
        }
        return new Item(t, t.label(), TreatmentAction.MAINTAIN, actionLabel(t, TreatmentAction.MAINTAIN), true,
                "\"%s\" withheld (Protocol 2): %s".formatted(action.label(), String.join("; ", unmet)));
    }

    static String actionLabel(TreatmentTarget target, TreatmentAction action) {
        return switch (target) {
            case DIALYSATE_CALCIUM -> action == TreatmentAction.MAINTAIN
                    ? "Maintain the current dialysate calcium concentration" : action.label();
            case VITAMIN_D_ANALOG -> action == TreatmentAction.SWITCH_TO_CALCITRIOL
                    ? "Switch vitamin D analog to calcitriol" : action.label() + " vitamin D analogs";
            case CPB -> action.label() + " CPB";
            case NCPB -> action.label() + " NCPB";
            default -> action.label() + " " + target.label().toLowerCase();
        };
    }
}
