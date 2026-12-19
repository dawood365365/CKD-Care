package com.ckdcare.clinical;

import com.ckdcare.clinical.ClinicalEnums.PthSection;

import static com.ckdcare.clinical.LabMath.fmt;

/**
 * Second step of the protocol: sub-classification by iPTH value and trend (deck slides 4, 9 and 10).
 *
 * <pre>
 * iPTH above target ──2 consecutive?── Yes ─► HIGH
 *                                   └─ No ──┐
 * iPTH within target ───────────────────────┼─► rise check:  current > riseMin AND current > riseFactor × previous ─ Yes ─► HIGH
 * iPTH below target ──2 consecutive?── No ──┘   fall check:  current < fallMax AND current < fallFactor × previous ─ Yes ─► LOW
 *                                   └─ Yes ─► LOW                                                                    No  ─► TARGET
 * </pre>
 *
 * "Previous" means the previous distinct PTH measurement. Without one, the consecutive and trend
 * checks cannot be satisfied, so the flowchart leads to the TARGET section.
 */
public final class PthClassifier {

    private PthClassifier() {
    }

    public static PthAssessment classify(int group, double currentPth, Double previousPth) {
        GroupThresholds t = GroupThresholds.forGroup(group);
        boolean hasPrevious = previousPth != null;

        if (currentPth > t.pthUpper() && hasPrevious && previousPth > t.pthUpper()) {
            return new PthAssessment(PthSection.HIGH,
                    "iPTH %s > %s on two consecutive measurements (previous %s)"
                            .formatted(fmt(currentPth), fmt(t.pthUpper()), fmt(previousPth)));
        }
        if (currentPth < t.pthLower() && hasPrevious && previousPth < t.pthLower()) {
            return new PthAssessment(PthSection.LOW,
                    "iPTH %s < %s on two consecutive measurements (previous %s)"
                            .formatted(fmt(currentPth), fmt(t.pthLower()), fmt(previousPth)));
        }
        if (hasPrevious && currentPth > t.riseMinimum() && currentPth > t.riseFactor() * previousPth) {
            return new PthAssessment(PthSection.HIGH,
                    "iPTH %s > %s and more than %s× the previous value (%s)"
                            .formatted(fmt(currentPth), fmt(t.riseMinimum()), fmt(t.riseFactor()), fmt(previousPth)));
        }
        if (hasPrevious && currentPth < t.fallMaximum() && currentPth < t.fallFactor() * previousPth) {
            return new PthAssessment(PthSection.LOW,
                    "iPTH %s < %s and below %s× the previous value (%s)"
                            .formatted(fmt(currentPth), fmt(t.fallMaximum()), fmt(t.fallFactor()), fmt(previousPth)));
        }

        String reason;
        if (!hasPrevious) {
            reason = "First PTH measurement – consecutive and trend checks need a previous value, so the protocol uses the target pathway";
        } else if (currentPth > t.pthUpper()) {
            reason = "iPTH %s > %s but not on two consecutive measurements and no rapid rise (previous %s)"
                    .formatted(fmt(currentPth), fmt(t.pthUpper()), fmt(previousPth));
        } else if (currentPth < t.pthLower()) {
            reason = "iPTH %s < %s but not on two consecutive measurements and no rapid fall (previous %s)"
                    .formatted(fmt(currentPth), fmt(t.pthLower()), fmt(previousPth));
        } else {
            reason = "iPTH %s within %s–%s with no rapid change (previous %s)"
                    .formatted(fmt(currentPth), fmt(t.pthLower()), fmt(t.pthUpper()), fmt(previousPth));
        }
        return new PthAssessment(PthSection.TARGET, reason);
    }

    public record PthAssessment(PthSection section, String reason) {
    }
}
