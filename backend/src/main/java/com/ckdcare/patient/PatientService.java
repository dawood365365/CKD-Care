package com.ckdcare.patient;

import com.ckdcare.common.ApiException;
import com.ckdcare.patient.PatientDtos.LatestVisit;
import com.ckdcare.patient.PatientDtos.PatientDetail;
import com.ckdcare.patient.PatientDtos.PatientRequest;
import com.ckdcare.patient.PatientDtos.PatientSummary;
import com.ckdcare.prescription.Prescription;
import com.ckdcare.prescription.PrescriptionRepository;
import com.ckdcare.security.CurrentUser;
import com.ckdcare.visit.Visit;
import com.ckdcare.visit.VisitRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class PatientService {

    private static final int MAX_RESULTS = 200;

    private final PatientRepository patients;
    private final VisitRepository visits;
    private final PrescriptionRepository prescriptions;
    private final CurrentUser currentUser;

    public PatientService(PatientRepository patients, VisitRepository visits, PrescriptionRepository prescriptions,
                          CurrentUser currentUser) {
        this.patients = patients;
        this.visits = visits;
        this.prescriptions = prescriptions;
        this.currentUser = currentUser;
    }

    /** FR-4: search by MRN (exact) or name (contains); a blank query lists all active patients. */
    @Transactional(readOnly = true)
    public List<PatientSummary> search(String query) {
        PageRequest page = PageRequest.of(0, MAX_RESULTS);
        List<Patient> found = query == null || query.isBlank()
                ? patients.findByArchivedFalseOrderByFullNameAsc(page)
                : patients.search(query.trim(), page);
        return found.stream().map(this::summary).toList();
    }

    /** FR-3: register with a unique MRN; duplicates are rejected with a link back to the existing record. */
    @Transactional
    public PatientDetail register(PatientRequest req) {
        String mrn = req.mrn().trim();
        patients.findByMrn(mrn).ifPresent(existing -> {
            ApiException ex = ApiException.conflict("DUPLICATE_MRN",
                    "A patient with MRN %s is already registered".formatted(existing.getMrn()));
            throw new DuplicatePatientException(ex, existing.getId());
        });
        Patient p = new Patient();
        apply(p, req);
        p.setCreatedBy(currentUser.reference());
        return detail(patients.save(p));
    }

    @Transactional
    public PatientDetail update(Long id, PatientRequest req) {
        Patient p = active(id);
        patients.findByMrn(req.mrn().trim())
                .filter(other -> !other.getId().equals(id))
                .ifPresent(other -> {
                    throw new DuplicatePatientException(ApiException.conflict("DUPLICATE_MRN",
                            "MRN %s belongs to another patient".formatted(other.getMrn())), other.getId());
                });
        apply(p, req);
        return detail(p);
    }

    @Transactional(readOnly = true)
    public PatientDetail get(Long id) {
        return detail(active(id));
    }

    public Patient active(Long id) {
        Patient p = patients.findById(id).orElseThrow(() -> ApiException.notFound("Patient"));
        if (p.isArchived()) {
            throw ApiException.notFound("Patient");
        }
        return p;
    }

    private static void apply(Patient p, PatientRequest req) {
        p.setMrn(req.mrn().trim());
        p.setFullName(req.fullName().trim());
        p.setAge(req.age());
        p.setSex(req.sex());
        p.setCarePathway(req.carePathway() == null ? Patient.CarePathway.HEMODIALYSIS : req.carePathway());
    }

    PatientSummary summary(Patient p) {
        return new PatientSummary(p.getId(), p.getMrn(), p.getFullName(), p.getAge(), p.getSex(), p.getCarePathway(),
                p.isArchived(), latest(p.getId()));
    }

    private PatientDetail detail(Patient p) {
        List<Visit> history = p.getId() == null ? List.of() : visits.findHistory(p.getId());
        return new PatientDetail(p.getId(), p.getMrn(), p.getFullName(), p.getAge(), p.getSex(), p.getCarePathway(),
                p.isArchived(), p.getCreatedAt(), p.getCreatedBy() == null ? null : p.getCreatedBy().getFullName(),
                history.size(), latest(p.getId()));
    }

    private LatestVisit latest(Long patientId) {
        if (patientId == null) {
            return null;
        }
        return visits.findLatestOnOrBefore(patientId, java.time.LocalDate.of(9999, 12, 31))
                .map(v -> new LatestVisit(v.getId(), v.getVisitDate(), v.getPatientGroup(), v.getPthSection(),
                        prescriptions.findByVisitId(v.getId()).map(Prescription::getStatus).orElse(null)))
                .orElse(null);
    }

    /** Carries the id of the existing record so the UI can offer "open existing patient". */
    public static class DuplicatePatientException extends ApiException {
        private final Long existingPatientId;

        DuplicatePatientException(ApiException base, Long existingPatientId) {
            super(base.getStatus(), base.getCode(), base.getMessage());
            this.existingPatientId = existingPatientId;
        }

        public Long getExistingPatientId() {
            return existingPatientId;
        }
    }
}
