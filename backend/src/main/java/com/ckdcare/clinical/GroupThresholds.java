package com.ckdcare.clinical;

/**
 * Group-specific targets from the CKD-MBD protocol deck (Recommendations.pptx, slides 9 and 10).
 *
 * <ul>
 *   <li>Group 1 = vascular calcification positive; Group 2 = negative (slide 3).</li>
 *   <li>PTH target range and trend triggers differ by group.</li>
 *   <li>The lower bound of the "normal" corrected calcium band differs by group (8.4 vs 9.0 mg/dL).</li>
 * </ul>
 */
public record GroupThresholds(
        int group,
        double pthUpper,          // iPTH above this = above target
        double pthLower,          // iPTH below this = below target
        double riseMinimum,       // "current iPTH > X and ..."
        double riseFactor,        // "... increased by > N times of previous one"
        double fallMaximum,       // "current iPTH < X and ..."
        double fallFactor,        // "... decreased by > N times of previous one"
        double calciumNormalLower // lower bound of the normal corrected Ca band in HIGH/LOW sections
) {
    public static final GroupThresholds GROUP_1 = new GroupThresholds(1, 300, 100, 200, 2.0, 150, 0.5, 8.4);
    public static final GroupThresholds GROUP_2 = new GroupThresholds(2, 585, 130, 450, 3.0, 180, 0.75, 9.0);

    public static GroupThresholds forGroup(int group) {
        return switch (group) {
            case 1 -> GROUP_1;
            case 2 -> GROUP_2;
            default -> throw new IllegalArgumentException("Unknown patient group: " + group);
        };
    }
}
