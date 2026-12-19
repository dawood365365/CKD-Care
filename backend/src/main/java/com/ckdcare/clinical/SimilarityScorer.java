package com.ckdcare.clinical;

import com.ckdcare.clinical.ClinicalEnums.EchoResult;

import java.util.ArrayList;
import java.util.List;

/**
 * Similar-case score (FR-8): one point for each of six attributes that falls in the same clinical band
 * as the current visit, giving 0–6 ("matched attributes / 6" in the A2 prototype).
 *
 * <p>Bands are taken from the protocol deck using the <em>current</em> patient's group thresholds, so both
 * visits are compared on the same scale. A raw-value distance breaks ties between equal scores.</p>
 */
public final class SimilarityScorer {

    /** Albumin band boundary (g/dL) – common hypoalbuminaemia cut-off; the deck has no albumin bands. */
    public static final double ALBUMIN_LOW = 3.5;

    private SimilarityScorer() {
    }

    public record Profile(double larScore, EchoResult echo, double pth, double correctedCalcium, double phosphate, Double albumin) {
    }

    public record Score(int score, List<String> matched, List<String> unmatched, double distance) {
    }

    public static Score score(int currentGroup, Profile current, Profile other) {
        GroupThresholds t = GroupThresholds.forGroup(currentGroup);
        List<String> matched = new ArrayList<>();
        List<String> unmatched = new ArrayList<>();

        record(matched, unmatched, "LAR score", larBand(current.larScore()) == larBand(other.larScore()));
        record(matched, unmatched, "Echocardiogram", current.echo() == other.echo());
        record(matched, unmatched, "iPTH", pthBand(t, current.pth()) == pthBand(t, other.pth()));
        record(matched, unmatched, "Corrected calcium", caBand(t, current.correctedCalcium()) == caBand(t, other.correctedCalcium()));
        record(matched, unmatched, "Phosphate", Bands.phosphate(current.phosphate()) == Bands.phosphate(other.phosphate()));
        boolean albuminMatch = current.albumin() != null && other.albumin() != null
                && (current.albumin() < ALBUMIN_LOW) == (other.albumin() < ALBUMIN_LOW);
        record(matched, unmatched, "Albumin", albuminMatch);

        double distance = Math.abs(current.pth() - other.pth()) / 1000.0
                + Math.abs(current.correctedCalcium() - other.correctedCalcium()) / 5.0
                + Math.abs(current.phosphate() - other.phosphate()) / 5.0
                + Math.abs(current.larScore() - other.larScore()) / 24.0
                + (current.albumin() != null && other.albumin() != null ? Math.abs(current.albumin() - other.albumin()) / 2.0 : 0.5);

        return new Score(matched.size(), List.copyOf(matched), List.copyOf(unmatched), distance);
    }

    private static void record(List<String> matched, List<String> unmatched, String name, boolean isMatch) {
        (isMatch ? matched : unmatched).add(name);
    }

    private static int larBand(double lar) {
        return lar > LabMath.LAR_CALCIFICATION_THRESHOLD ? 1 : 0;
    }

    private static int pthBand(GroupThresholds t, double pth) {
        return pth > t.pthUpper() ? 2 : pth < t.pthLower() ? 0 : 1;
    }

    private static int caBand(GroupThresholds t, double ca) {
        if (ca > Bands.CALCIUM_HIGH) return 3;
        if (ca >= t.calciumNormalLower()) return 2;
        if (ca >= Bands.CALCIUM_VERY_LOW) return 1;
        return 0;
    }
}
