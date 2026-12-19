package com.ckdcare.clinical;

import com.ckdcare.clinical.ClinicalEnums.CalciumBand;
import com.ckdcare.clinical.ClinicalEnums.EchoResult;
import com.ckdcare.clinical.ClinicalEnums.PhosphateBand;
import com.ckdcare.clinical.ClinicalEnums.PthSection;
import com.ckdcare.clinical.ClinicalEnums.TreatmentAction;
import com.ckdcare.clinical.ClinicalEnums.TreatmentTarget;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Test lab profiles for both patient groups (proposal success criterion 2). */
class ClinicalRulesTest {

    @Nested
    class Grouping {
        @ParameterizedTest(name = "LAR {0}, echo {1} -> group {2}")
        @CsvSource({
                "6,   NEGATIVE, 1",
                "5.5, NEGATIVE, 1",
                "5,   NEGATIVE, 2",
                "0,   POSITIVE, 1",
                "2,   NEGATIVE, 2",
                "12,  POSITIVE, 1"})
        void assignsGroupFromLarAndEcho(double lar, EchoResult echo, int expected) {
            assertThat(LabMath.assignGroup(lar, echo).group()).isEqualTo(expected);
        }
    }

    @Nested
    class CorrectedCalcium {
        @Test
        void appliesDeckFormula() {
            assertThat(LabMath.correctedCalcium(8.0, 3.0)).isEqualTo(8.8);
            assertThat(LabMath.correctedCalcium(9.5, 4.5)).isEqualTo(9.1);
        }

        @Test
        void usesMeasuredCalciumWhenAlbuminMissing() {
            assertThat(LabMath.correctedCalcium(9.2, null)).isEqualTo(9.2);
        }
    }

    @Nested
    class PthSections {
        @ParameterizedTest(name = "group {0}: PTH {1} after {2} -> {3}")
        @CsvSource(nullValues = "null", value = {
                // group 1 (target 100–300)
                "1, 450,  350,  HIGH",    // two consecutive > 300
                "1, 450,  250,  TARGET",  // > 300 once, not > 2x previous
                "1, 450,  200,  HIGH",    // > 200 and > 2x previous
                "1, 250,  100,  HIGH",    // within range but rapid rise
                "1, 200,  100,  TARGET",  // exactly 2x is not "> 2 times"
                "1, 80,   90,   LOW",     // two consecutive < 100
                "1, 80,   120,  TARGET",  // < 100 once, not < 0.5x previous
                "1, 120,  300,  LOW",     // < 150 and < 0.5x previous
                "1, 900,  null, TARGET",  // first measurement
                // group 2 (target 130–585)
                "2, 700,  600,  HIGH",
                "2, 700,  400,  TARGET",
                "2, 500,  150,  HIGH",    // > 450 and > 3x previous
                "2, 500,  200,  TARGET",
                "2, 100,  120,  LOW",
                "2, 170,  240,  LOW",     // < 180 and < 0.75x previous
                "2, 170,  220,  TARGET"})
        void classifiesByValueAndTrend(int group, double pth, Double previous, PthSection expected) {
            assertThat(PthClassifier.classify(group, pth, previous).section()).isEqualTo(expected);
        }
    }

    @Nested
    class CalciumAndPhosphateBands {
        @ParameterizedTest(name = "group {0}, {1}: Ca {2} -> {3}")
        @CsvSource({
                "1, HIGH,   10.3, HIGH",
                "1, HIGH,   10.2, NORMAL",
                "1, HIGH,   8.4,  NORMAL",
                "1, HIGH,   8.3,  LOW",
                "1, HIGH,   7.4,  VERY_LOW",
                "2, LOW,    8.8,  LOW",     // group 2 normal band starts at 9.0
                "2, LOW,    9.0,  NORMAL",
                "1, TARGET, 8.0,  NORMAL",  // target pathway: single 7.5–10.2 band
                "2, TARGET, 7.6,  NORMAL"})
        void bandsCalcium(int group, PthSection section, double ca, CalciumBand expected) {
            assertThat(Bands.calcium(group, section, ca)).isEqualTo(expected);
        }

        @Test
        void bandsPhosphateAndFlagsTargetGap() {
            assertThat(Bands.phosphate(5.6)).isEqualTo(PhosphateBand.HIGH);
            assertThat(Bands.phosphate(5.5)).isEqualTo(PhosphateBand.NORMAL);
            assertThat(Bands.phosphate(3.4)).isEqualTo(PhosphateBand.LOW);
            assertThat(Bands.phosphateGapNote(PthSection.TARGET, 5.2)).isNotNull();
            assertThat(Bands.phosphateGapNote(PthSection.HIGH, 5.2)).isNull();
        }
    }

    @Nested
    class RuleTableCoverage {
        @Test
        void hasOneRowPerFlowchartPath() {
            // HIGH: 4 Ca x 3 P + 3 extra cinacalcet variants = 15; TARGET: 3 x 3 = 9; LOW: 4 x 3 = 12
            assertThat(RuleTable.all()).hasSize(36);
            assertThat(RuleTable.all().values()).extracting(RuleTable.Row::sourceSlide).doesNotHaveDuplicates();
        }

        @Test
        void everyReachableCombinationResolves() {
            for (PthSection s : PthSection.values()) {
                for (CalciumBand c : CalciumBand.values()) {
                    if (s == PthSection.TARGET && c == CalciumBand.LOW) {
                        assertThatThrownBy(() -> RuleTable.lookup(s, c, PhosphateBand.NORMAL, false))
                                .isInstanceOf(IllegalStateException.class);
                        continue;
                    }
                    for (PhosphateBand p : PhosphateBand.values()) {
                        for (boolean cin100 : new boolean[]{false, true}) {
                            assertThat(RuleTable.lookup(s, c, p, cin100)).isNotNull();
                        }
                    }
                }
            }
        }
    }

    @Nested
    class Recommendations {
        private final CurrentTreatment takingEverything =
                new CurrentTreatment(60, true, true, true, 800, true, 1.5, "test");

        private RecommendationEngine.Result run(int group, double pth, Double prev, double ca, double p, CurrentTreatment cur) {
            return RecommendationEngine.recommend(new RecommendationEngine.Input(group, pth, prev, ca, p, 40.0, null, 0, cur));
        }

        private TreatmentAction action(RecommendationEngine.Result r, TreatmentTarget t) {
            return r.items().stream().filter(i -> i.target() == t).findFirst().orElseThrow().action();
        }

        @Test
        void slide12_highPthHighCaHighP() {
            var r = run(1, 450, 350.0, 10.6, 6.2, takingEverything.withSource("t"));
            assertThat(r.sourceSlide()).isEqualTo(12);
            assertThat(action(r, TreatmentTarget.CINACALCET)).isEqualTo(TreatmentAction.START_OR_INCREASE);
            assertThat(action(r, TreatmentTarget.CALCITRIOL)).isEqualTo(TreatmentAction.STOP);
            assertThat(action(r, TreatmentTarget.NCPB)).isEqualTo(TreatmentAction.START_OR_INCREASE);
            assertThat(r.advice()).extracting(RecommendationEngine.Advice::code).contains("DIET_PHOSPHATE");
        }

        @Test
        void slides18and19_cinacalcetDoseVariant() {
            var below = run(1, 450, 350.0, 9.0, 6.0, takingEverything);
            var atMax = run(1, 450, 350.0, 9.0, 6.0,
                    new CurrentTreatment(100, true, true, true, 800, true, 1.5, "t"));
            assertThat(below.sourceSlide()).isEqualTo(18);
            assertThat(atMax.sourceSlide()).isEqualTo(19);
            assertThat(action(atMax, TreatmentTarget.CINACALCET)).isEqualTo(TreatmentAction.MAINTAIN);
            assertThat(action(atMax, TreatmentTarget.VITAMIN_D_ANALOG)).isEqualTo(TreatmentAction.START_OR_INCREASE);
        }

        @Test
        void group2UsesItsOwnThresholds() {
            // PTH 450 is above target for group 1 but within target for group 2
            var r = run(2, 450, 400.0, 9.5, 4.5, takingEverything);
            assertThat(r.pthSection()).isEqualTo(PthSection.TARGET);
            assertThat(r.sourceSlide()).isEqualTo(47);
        }

        @Test
        void lowPthSection() {
            var r = run(1, 80, 90.0, 9.0, 4.0, takingEverything);
            assertThat(r.pthSection()).isEqualTo(PthSection.LOW);
            assertThat(r.sourceSlide()).isEqualTo(65);
            assertThat(action(r, TreatmentTarget.CPB)).isEqualTo(TreatmentAction.STOP);
        }

        @Test
        void cpbIncreaseWithheldAboveElementalCalciumLimit() {
            var heavyCalcium = new CurrentTreatment(0, true, false, true, 1800, false, 1.25, "t");
            var r = run(1, 200, 210.0, 7.2, 4.0, heavyCalcium); // TARGET, very low Ca -> start CPB (slide 53)
            assertThat(r.sourceSlide()).isEqualTo(53);
            var cpb = r.items().stream().filter(i -> i.target() == TreatmentTarget.CPB).findFirst().orElseThrow();
            assertThat(cpb.action()).isEqualTo(TreatmentAction.MAINTAIN);
            assertThat(cpb.note()).contains("1500");
        }

        @Test
        void dialysateIncreaseOnlyWhenProtocol2ConditionsMet() {
            var eligible = new CurrentTreatment(0, false, false, true, 600, false, 1.25, "t");
            var onCinacalcet = new CurrentTreatment(30, false, false, true, 600, false, 1.25, "t");
            assertThat(action(run(1, 200, 210.0, 7.2, 4.0, eligible), TreatmentTarget.DIALYSATE_CALCIUM))
                    .isEqualTo(TreatmentAction.INCREASE_BY_0_25);
            assertThat(action(run(1, 200, 210.0, 7.2, 4.0, onCinacalcet), TreatmentTarget.DIALYSATE_CALCIUM))
                    .isEqualTo(TreatmentAction.MAINTAIN);
        }

        @Test
        void dialysateReduceOnlyWithoutCpbAndVitaminD() {
            var eligible = new CurrentTreatment(30, false, false, false, 0, true, 1.75, "t");
            var r = run(1, 200, 210.0, 10.8, 4.0, eligible); // slide 41
            assertThat(action(r, TreatmentTarget.DIALYSATE_CALCIUM)).isEqualTo(TreatmentAction.REDUCE_BY_0_25);
            assertThat(action(run(1, 200, 210.0, 10.8, 4.0, takingEverything), TreatmentTarget.DIALYSATE_CALCIUM))
                    .isEqualTo(TreatmentAction.MAINTAIN);
        }

        @Test
        void stopOrMaintainIsNotApplicableWhenDrugNotTaken() {
            var r = run(1, 200, 210.0, 10.8, 4.0, CurrentTreatment.none("t"));
            var calcitriol = r.items().stream().filter(i -> i.target() == TreatmentTarget.CALCITRIOL).findFirst().orElseThrow();
            assertThat(calcitriol.action()).isEqualTo(TreatmentAction.STOP);
            assertThat(calcitriol.applicable()).isFalse();
        }

        @Test
        void conditionalAdvice() {
            var r = RecommendationEngine.recommend(new RecommendationEngine.Input(
                    1, 650, 600.0, 9.0, 3.0, 22.0, 620.0, 3, takingEverything));
            assertThat(r.advice()).extracting(RecommendationEngine.Advice::code)
                    .containsExactlyInAnyOrder("NUTRITIONAL_VITAMIN_D", "PARATHYROID_WORKUP", "NUTRITION");
        }
    }

    @Nested
    class Similarity {
        @Test
        void identicalProfilesScoreSix() {
            var p = new SimilarityScorer.Profile(7, EchoResult.POSITIVE, 450, 9.0, 6.0, 3.8);
            assertThat(SimilarityScorer.score(1, p, p).score()).isEqualTo(6);
        }

        @Test
        void countsMatchingBandsOnly() {
            var a = new SimilarityScorer.Profile(7, EchoResult.POSITIVE, 450, 9.0, 6.0, 3.8);
            var b = new SimilarityScorer.Profile(2, EchoResult.POSITIVE, 520, 10.8, 5.8, null);
            var s = SimilarityScorer.score(1, a, b);
            assertThat(s.score()).isEqualTo(3); // echo, PTH band, phosphate band
            assertThat(s.unmatched()).containsExactlyInAnyOrder("LAR score", "Corrected calcium", "Albumin");
        }
    }

    @Nested
    class Validity {
        @Test
        void validityWindowsFollowTestFrequency() {
            LocalDate visit = LocalDate.of(2026, 6, 30);
            assertThat(LabValidity.CHEMISTRY.isValid(visit.minusDays(30), visit)).isTrue();
            assertThat(LabValidity.CHEMISTRY.isValid(visit.minusDays(31), visit)).isFalse();
            assertThat(LabValidity.PTH.isValid(visit.minusDays(90), visit)).isTrue();
            assertThat(LabValidity.LAR.isValid(visit.minusDays(366), visit)).isFalse();
            assertThat(LabValidity.ECHO.isValid(visit.plusDays(1), visit)).isFalse();
            assertThat(Arrays.stream(LabValidity.values()).map(LabValidity::days)).containsExactly(30, 90, 365, 365);
        }
    }
}
