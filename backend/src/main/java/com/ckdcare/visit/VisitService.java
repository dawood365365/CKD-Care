package com.ckdcare.visit;

import com.ckdcare.clinical.LabMath;
import com.ckdcare.clinical.LabValidity;
import com.ckdcare.clinical.PthClassifier;
import com.ckdcare.common.ApiException;
import com.ckdcare.common.FieldValidationException;
import com.ckdcare.patient.Patient;
import com.ckdcare.patient.PatientService;
import com.ckdcare.prescription.Prescription;
import com.ckdcare.prescription.PrescriptionRepository;
import com.ckdcare.security.CurrentUser;
import com.ckdcare.visit.VisitDtos.ReusableResponse;
import com.ckdcare.visit.VisitDtos.ReusableResult;
import com.ckdcare.visit.VisitDtos.VisitDto;
import com.ckdcare.visit.VisitDtos.VisitRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class VisitService {

    private final VisitRepository visits;
    private final PatientService patients;
    private final PrescriptionRepository prescriptions;
    private final CurrentUser currentUser;

    public VisitService(VisitRepository visits, PatientService patients, PrescriptionRepository prescriptions,
                        CurrentUser currentUser) {
        this.visits = visits;
        this.patients = patients;
        this.prescriptions = prescriptions;
        this.currentUser = currentUser;
    }

    /** FR-6 / FR-11: all active visits of a patient, oldest first (also feeds the trend charts). */
    @Transactional(readOnly = true)
    public List<VisitDto> history(Long patientId) {
        patients.active(patientId);
        List<Visit> list = visits.findHistory(patientId);
        Map<Long, Prescription> rx = prescriptions.findByVisitIdIn(list.stream().map(Visit::getId).toList()).stream()
                .collect(Collectors.toMap(p -> p.getVisit().getId(), Function.identity()));
        return list.stream().map(v -> VisitDto.of(v, rx.get(v.getId()))).toList();
    }

    @Transactional(readOnly = true)
    public VisitDto get(Long visitId) {
        Visit v = active(visitId);
        return VisitDto.of(v, prescriptions.findByVisitId(visitId).orElse(null));
    }

    /** FR-5: earlier results that are still valid for a visit on {@code visitDate} and may be reused. */
    @Transactional(readOnly = true)
    public ReusableResponse reusable(Long patientId, LocalDate visitDate) {
        patients.active(patientId);
        List<Visit> earlier = visits.findHistory(patientId).stream()
                .filter(v -> v.getVisitDate().isBefore(visitDate))
                .toList();
        if (earlier.isEmpty()) {
            return new ReusableResponse(visitDate, null, null, true, List.of(), List.of());
        }
        Visit previous = earlier.getLast();
        List<ReusableResult> reusable = new ArrayList<>();
        List<String> expired = new ArrayList<>();

        latestBy(earlier, Visit::getPthMeasuredOn).ifPresent(v -> add(reusable, expired, LabValidity.PTH, v.getPthMeasuredOn(),
                visitDate, v.getPth(), null, null, null, null, null));
        latestBy(earlier, Visit::getChemistryMeasuredOn).ifPresent(v -> add(reusable, expired, LabValidity.CHEMISTRY,
                v.getChemistryMeasuredOn(), visitDate, null, v.getCalcium(), v.getAlbumin(), v.getPhosphate(), v.getVitaminD25(), null));
        latestBy(earlier, Visit::getLarMeasuredOn).ifPresent(v -> add(reusable, expired, LabValidity.LAR, v.getLarMeasuredOn(),
                visitDate, v.getLarScore(), null, null, null, null, null));
        latestBy(earlier, Visit::getEchoMeasuredOn).ifPresent(v -> add(reusable, expired, LabValidity.ECHO, v.getEchoMeasuredOn(),
                visitDate, null, null, null, null, null, v.getEchoResult()));

        return new ReusableResponse(visitDate, previous.getVisitDate(),
                ChronoUnit.DAYS.between(previous.getVisitDate(), visitDate), false, reusable, expired);
    }

    @Transactional
    public VisitDto create(Long patientId, VisitRequest req) {
        Patient patient = patients.active(patientId);
        if (visits.existsByPatientIdAndVisitDateAndArchivedFalse(patientId, req.visitDate())) {
            throw ApiException.conflict("DUPLICATE_VISIT",
                    "A visit on %s already exists for this patient. Open it to correct the results.".formatted(req.visitDate()));
        }
        Visit v = new Visit();
        v.setPatient(patient);
        v.setCreatedBy(currentUser.reference());
        apply(v, req);
        return VisitDto.of(visits.save(v), null);
    }

    /** Correct the results of a visit. Not allowed once a prescription for it has been approved. */
    @Transactional
    public VisitDto update(Long visitId, VisitRequest req) {
        Visit v = active(visitId);
        Optional<Prescription> rx = prescriptions.findByVisitId(visitId);
        if (rx.isPresent() && rx.get().getStatus() == Prescription.Status.APPROVED) {
            throw ApiException.conflict("VISIT_LOCKED", "This visit has an approved prescription and can no longer be changed");
        }
        if (!v.getVisitDate().equals(req.visitDate())
                && visits.existsByPatientIdAndVisitDateAndArchivedFalse(v.getPatient().getId(), req.visitDate())) {
            throw ApiException.conflict("DUPLICATE_VISIT", "Another visit already exists on " + req.visitDate());
        }
        apply(v, req);
        return VisitDto.of(v, rx.orElse(null));
    }

    public Visit active(Long visitId) {
        Visit v = visits.findById(visitId).orElseThrow(() -> ApiException.notFound("Visit"));
        if (v.isArchived() || v.getPatient().isArchived()) {
            throw ApiException.notFound("Visit");
        }
        return v;
    }

    private void apply(Visit v, VisitRequest req) {
        LocalDate date = req.visitDate();
        LocalDate pthOn = orDate(req.pthMeasuredOn(), date);
        LocalDate chemOn = orDate(req.chemistryMeasuredOn(), date);
        LocalDate larOn = orDate(req.larMeasuredOn(), date);
        LocalDate echoOn = orDate(req.echoMeasuredOn(), date);

        Map<String, String> errors = new LinkedHashMap<>();
        checkDate(errors, "pthMeasuredOn", LabValidity.PTH, pthOn, date);
        checkDate(errors, "chemistryMeasuredOn", LabValidity.CHEMISTRY, chemOn, date);
        checkDate(errors, "larMeasuredOn", LabValidity.LAR, larOn, date);
        checkDate(errors, "echoMeasuredOn", LabValidity.ECHO, echoOn, date);
        if (!errors.isEmpty()) {
            throw new FieldValidationException(errors);
        }

        v.setVisitDate(date);
        v.setPth(req.pth());
        v.setPthMeasuredOn(pthOn);
        v.setCalcium(req.calcium());
        v.setAlbumin(req.albumin());
        v.setPhosphate(req.phosphate());
        v.setChemistryMeasuredOn(chemOn);
        v.setVitaminD25(req.vitaminD25());
        v.setCorrectedCalcium(LabMath.correctedCalcium(req.calcium(), req.albumin()));
        v.setLarScore(req.larScore());
        v.setLarMeasuredOn(larOn);
        v.setEchoResult(req.echoResult());
        v.setEchoMeasuredOn(echoOn);

        // FR-7: the group is re-assessed on every submission and stored with the visit.
        v.setPatientGroup(LabMath.assignGroup(req.larScore(), req.echoResult()).group());
        Double previousPth = previousPth(v.getPatient().getId(), pthOn, v.getId());
        v.setPthSection(PthClassifier.classify(v.getPatientGroup(), req.pth(), previousPth).section());
    }

    /** The previous distinct PTH measurement (a reused PTH value is not compared with itself). */
    public Double previousPth(Long patientId, LocalDate pthMeasuredOn, Long excludeVisitId) {
        return visits.findHistory(patientId).stream()
                .filter(o -> excludeVisitId == null || !o.getId().equals(excludeVisitId))
                .filter(o -> o.getPthMeasuredOn().isBefore(pthMeasuredOn))
                .max(Comparator.comparing(Visit::getPthMeasuredOn).thenComparing(Visit::getVisitDate))
                .map(Visit::getPth)
                .orElse(null);
    }

    private static void checkDate(Map<String, String> errors, String field, LabValidity validity, LocalDate measuredOn,
                                  LocalDate visitDate) {
        if (measuredOn.isAfter(visitDate)) {
            errors.put(field, "The measurement date cannot be after the visit date");
        } else if (!validity.isValid(measuredOn, visitDate)) {
            errors.put(field, "%s results are only valid for %d days – enter a new result"
                    .formatted(validity.label(), validity.days()));
        }
    }

    private static LocalDate orDate(LocalDate d, LocalDate fallback) {
        return d == null ? fallback : d;
    }

    private static Optional<Visit> latestBy(List<Visit> list, Function<Visit, LocalDate> date) {
        return list.stream().max(Comparator.comparing(date).thenComparing(Visit::getVisitDate));
    }

    private static void add(List<ReusableResult> reusable, List<String> expired, LabValidity validity, LocalDate measuredOn,
                            LocalDate visitDate, Double value, Double ca, Double alb, Double p, Double vitD,
                            com.ckdcare.clinical.ClinicalEnums.EchoResult echo) {
        if (validity.isValid(measuredOn, visitDate)) {
            reusable.add(new ReusableResult(validity.name(), validity.label(), validity.days(), measuredOn,
                    ChronoUnit.DAYS.between(measuredOn, visitDate), value, ca, alb, p, vitD, echo));
        } else {
            expired.add(validity.name());
        }
    }
}
