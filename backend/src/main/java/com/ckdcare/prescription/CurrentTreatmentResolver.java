package com.ckdcare.prescription;

import com.ckdcare.clinical.CurrentTreatment;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

/** Derives the Protocol 2 "current treatment" answers from the last approved prescription. */
@Component
public class CurrentTreatmentResolver {

    private final PrescriptionRepository prescriptions;

    public CurrentTreatmentResolver(PrescriptionRepository prescriptions) {
        this.prescriptions = prescriptions;
    }

    public CurrentTreatment forVisit(Long patientId, LocalDate visitDate) {
        return prescriptions.findLastApprovedBefore(patientId, visitDate)
                .map(p -> fromPrescription(p, "Last approved prescription (visit of %s)".formatted(p.getVisit().getVisitDate())))
                .orElseGet(() -> CurrentTreatment.none("No earlier approved prescription – assumed not on CKD-MBD medication"));
    }

    public static CurrentTreatment fromPrescription(Prescription p, String source) {
        List<PrescriptionItem> items = p.getItems();
        double cinacalcet = items.stream()
                .filter(i -> i.getDrug().getDrugClass() == Drug.DrugClass.CINACALCET)
                .mapToDouble(PrescriptionItem::getDailyEquivalent).sum();
        return new CurrentTreatment(
                cinacalcet,
                takes(items, Drug.DrugClass.CALCITRIOL),
                takes(items, Drug.DrugClass.VITAMIN_D_ANALOG),
                takes(items, Drug.DrugClass.CPB),
                PrescriptionDtos.elementalCalcium(items),
                takes(items, Drug.DrugClass.NCPB),
                p.getDialysateCalcium(),
                source);
    }

    private static boolean takes(List<PrescriptionItem> items, Drug.DrugClass cls) {
        return items.stream().anyMatch(i -> i.getDrug().getDrugClass() == cls && i.getDose() > 0);
    }
}
