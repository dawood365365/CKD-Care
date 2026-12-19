package com.ckdcare.clinical;

/** Small value types shared by the clinical rules. Kept together so the rule vocabulary lives in one file. */
public final class ClinicalEnums {

    private ClinicalEnums() {
    }

    public enum EchoResult { POSITIVE, NEGATIVE }

    /** PTH sub-classification (protocol deck slide 4). */
    public enum PthSection {
        HIGH("Above target – high-turnover bone disease"),
        TARGET("Within target range"),
        LOW("Below target – low-turnover bone disease");

        private final String label;

        PthSection(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    /** Corrected calcium band. The TARGET section only uses HIGH, NORMAL and VERY_LOW (3 bands). */
    public enum CalciumBand { HIGH, NORMAL, LOW, VERY_LOW }

    public enum PhosphateBand { HIGH, NORMAL, LOW }

    /** Rows of the "Protocol 1" recommendation sheet (deck slide 6). */
    public enum TreatmentTarget {
        CINACALCET("Cinacalcet"),
        CALCITRIOL("Calcitriol"),
        VITAMIN_D_ANALOG("Vitamin D analogs"),
        CPB("Calcium-based phosphate binder (CPB)"),
        NCPB("Non-calcium-based phosphate binder (NCPB)"),
        DIALYSATE_CALCIUM("Dialysate calcium concentration");

        private final String label;

        TreatmentTarget(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    public enum TreatmentAction {
        START_OR_INCREASE("Start or increase"),
        MAINTAIN("Maintain"),
        DECREASE("Decrease"),
        STOP("Stop"),
        SWITCH_TO_CALCITRIOL("Switch to calcitriol"),
        INCREASE_BY_0_25("Increase by 0.25 mmol/L"),
        REDUCE_BY_0_25("Reduce by 0.25 mmol/L");

        private final String label;

        TreatmentAction(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }
}
