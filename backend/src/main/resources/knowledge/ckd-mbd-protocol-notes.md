# Hospital CKD-MBD protocol notes

Hospital CKD-MBD treatment protocol for adult hemodialysis patients, transcribed from the protocol
slides (Recommendations deck). Suggestions are decision support for training; the treating doctor
decides and an attending approves the prescription.

## 1. Laboratory tests and how long each result stays valid (deck slide 2)

A visit stores each result with the date it was measured. A result from an earlier visit can be
reused only while it is still valid:

| Test | Valid for |
|---|---|
| Calcium, albumin, phosphate (and optional 25-OH vitamin D) | 30 days |
| iPTH | 90 days |
| LAR (Kauppila score 0–24), echocardiogram | 365 days |

Units: iPTH in pg/mL; Ca and P in mg/dL; albumin in g/dL; 25-OH vitamin D in ng/mL; dialysate Ca in mmol/L.

## 2. Group 1 and Group 2: assignment by vascular or valvular calcification

A patient is placed in **Group 1** (vascular or valvular calcification present) when the lateral abdominal
X-ray (LAR, Kauppila score) is above 5 **or** the echocardiogram is positive for valvular calcification.
Otherwise the patient is in **Group 2** (no calcification). Group 1 patients have lower PTH targets
(100–300 pg/mL) than Group 2 patients (130–585 pg/mL). The group is decided again at every visit,
because it can change.

## 3. Corrected calcium formula (albumin correction)

`corrected Ca = Ca + 0.8 × (4 − albumin)`. If no albumin is recorded, the measured Ca is used and the review page says so.

## 4. PTH targets for Group 1 and Group 2, and the PTH section (HIGH / TARGET / LOW)

PTH target range: Group 1 100–300 pg/mL; Group 2 130–585 pg/mL.
Sudden rise: Group 1 current PTH > 200 and more than 2 × the previous value; Group 2 current > 450 and more than 3 × previous.
Sudden fall: Group 1 current PTH < 150 and less than 0.5 × previous; Group 2 current < 180 and less than 0.75 × previous.
Lower limit of normal corrected calcium: Group 1 8.4 mg/dL; Group 2 9.0 mg/dL.

| | Group 1 | Group 2 |
|---|---|---|
| Upper limit | 300 | 585 |
| Lower limit | 100 | 130 |
| Sudden rise | current > 200 **and** > 2 × previous | current > 450 **and** > 3 × previous |
| Sudden fall | current < 150 **and** < 0.5 × previous | current < 180 **and** < 0.75 × previous |
| Ca normal-low | 8.4 | 9.0 |

* **HIGH**: PTH is above the upper limit on two consecutive distinct measurements, **or** there was a sudden rise.
* **LOW**: PTH is below the lower limit on two consecutive distinct measurements, **or** there was a sudden fall.
* **TARGET**: anything else, including a first measurement with nothing before it to compare.

"Previous" means the previous *distinct* PTH measurement. A PTH result reused from an earlier visit is not counted twice.

## 5. Calcium bands and phosphate bands (high, normal, low)

* Corrected Ca: **HIGH** if > 10.2; **NORMAL** from the group's normal-low up to 10.2; **LOW** from 7.5 up to the normal-low; **VERY LOW** if < 7.5. The TARGET section uses only three Ca bands (high / normal / low).
* Phosphate: **HIGH** if > 5.5; **NORMAL** from 3.5 to 5.5; **LOW** if < 3.5.
* Values exactly on a boundary belong to the inner (normal) band.

## 6. Protocol 1: treatment decision table

The protocol has 36 decision rows keyed by *PTH section × Ca band × P band* (plus a cinacalcet variant, see §7). Each row
gives one action for each treatment target (cinacalcet, calcitriol, vitamin D analog, calcium-based
binder, non-calcium binder, dialysate calcium) and the slide it was transcribed from.

## 7. Protocol 2: adjustments for current treatment (cinacalcet dose, calcium ceiling, dialysate calcium)

Current treatment is taken from the patient's last **approved** prescription. The clinician can
override it on the review page ("Adjust"), which recalculates the suggestion. The recalculation is not saved.

1. **Cinacalcet ≥ 100 mg/day** selects a different row, but only for PTH HIGH with normal Ca
   (slides 19 / 22 / 25 instead of 18 / 21 / 24).
2. **Calcium ceiling:** if elemental Ca from binders is > 1500 mg/day, "start / increase CPB" is
   replaced by *Maintain*, with a note. Elemental fractions: carbonate 40%, acetate 25%, citrate 21%.
3. **Dialysate +0.25** applies only if the dialysate is < 1.5 mmol/L, the patient takes a CPB, and takes no cinacalcet.
   Otherwise the action is *Maintain*, with the reason.
4. **Dialysate −0.25** applies only if the dialysate is ≥ 1.5 mmol/L, the patient takes no CPB, and takes no calcitriol or vitamin D analog.
   Otherwise the action is *Maintain*, with the reason.
5. "Maintain / decrease / stop / switch" for a drug the patient does not take is shown as
   **not applicable**. It is struck through, not hidden.

### Advice lines: vitamin D, parathyroid work-up, diet

* 25-OH vitamin D < 30 ng/mL leads to *ergocalciferol* advice. If 25-OH vitamin D is not recorded, the advice is *check 25-OH vitamin D*.
* If the average of the last 3 distinct PTH values is > 500 pg/mL, the advice is *consider parathyroid work-up*.
* Phosphate HIGH leads to dietary phosphate advice. Phosphate LOW leads to nutrition review.

## 8. Comparable case (similar patient) score

CKD Care searches only **other** patients' visits. Each of six attributes scores 1 point when both
visits fall in the same band: LAR (> 5 or not), echo, PTH section, corrected Ca band, P band, and
albumin (≥ 3.5 or not). Candidates are ranked by score. Ties go first to the same group, then to a
visit with an approved prescription, then to the smallest raw distance. The case is shown for
context only.

## 9. Interpretations made where the protocol deck is ambiguous

| # | Point | What CKD Care does |
|---|---|---|
| 1 | Slide 79 (PTH LOW, Ca very low) says *maintain* cinacalcet, calcitriol and analogs, where slides 75 and 77 say *decrease*. | Follows slide 79 as written (blue boxes). Flagged. |
| 2 | In the TARGET section the deck's phosphate bands are 3.5–5.0 and > 5.5, so P from 5.0 to 5.5 is not covered. | Treats it as normal and adds a note on the review page. |
| 3 | "Decreased by > 0.75 times" | Read as current < 0.75 × previous. |
| 4 | The albumin band at 3.5 g/dL used in similarity scoring | Our choice. It is not in the deck. |
| 5 | Calcium citrate at 21% elemental Ca | Standard pharmacology value. It is not in the deck. |
| 6 | Window for "average PTH" | The last 3 distinct measurements. Our choice. |

The suggestion is decision support only. The treating doctor makes the prescription, and an
attending doctor must approve a junior doctor's draft.
