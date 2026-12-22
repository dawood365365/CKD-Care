package com.ckdcare.admin;

import com.ckdcare.common.ApiException;
import com.ckdcare.patient.Patient;
import com.ckdcare.patient.PatientRepository;
import com.ckdcare.visit.Visit;
import com.ckdcare.visit.VisitRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * Soft delete (archive) of patients and visits – administrators only. Records are hidden from clinical
 * screens but never removed, so the audit trail of approved prescriptions is kept.
 */
@RestController
@RequestMapping("/api/admin")
public class AdminRecordsController {

    private final PatientRepository patients;
    private final VisitRepository visits;

    public AdminRecordsController(PatientRepository patients, VisitRepository visits) {
        this.patients = patients;
        this.visits = visits;
    }

    public record AdminPatientRow(Long id, String mrn, String fullName, boolean archived) {
    }

    public record AdminVisitRow(Long id, LocalDate visitDate, boolean archived) {
    }

    @GetMapping("/patients")
    @Transactional(readOnly = true)
    List<AdminPatientRow> patients(@RequestParam(name = "q", required = false) String q) {
        return patients.findAll(PageRequest.of(0, 500, Sort.by("fullName"))).stream()
                .filter(p -> q == null || q.isBlank()
                        || p.getMrn().equalsIgnoreCase(q.trim())
                        || p.getFullName().toLowerCase().contains(q.trim().toLowerCase()))
                .map(p -> new AdminPatientRow(p.getId(), p.getMrn(), p.getFullName(), p.isArchived()))
                .toList();
    }

    @GetMapping("/patients/{id}/visits")
    @Transactional(readOnly = true)
    List<AdminVisitRow> visits(@PathVariable Long id) {
        return visits.findAll(Sort.by("visitDate")).stream()
                .filter(v -> v.getPatient().getId().equals(id))
                .map(v -> new AdminVisitRow(v.getId(), v.getVisitDate(), v.isArchived()))
                .toList();
    }

    @PostMapping("/patients/{id}/archive")
    @Transactional
    AdminPatientRow archivePatient(@PathVariable Long id) {
        return setPatientArchived(id, true);
    }

    @PostMapping("/patients/{id}/restore")
    @Transactional
    AdminPatientRow restorePatient(@PathVariable Long id) {
        return setPatientArchived(id, false);
    }

    @PostMapping("/visits/{id}/archive")
    @Transactional
    AdminVisitRow archiveVisit(@PathVariable Long id) {
        Visit v = visits.findById(id).orElseThrow(() -> ApiException.notFound("Visit"));
        v.setArchived(true);
        return new AdminVisitRow(v.getId(), v.getVisitDate(), true);
    }

    private AdminPatientRow setPatientArchived(Long id, boolean archived) {
        Patient p = patients.findById(id).orElseThrow(() -> ApiException.notFound("Patient"));
        p.setArchived(archived);
        return new AdminPatientRow(p.getId(), p.getMrn(), p.getFullName(), p.isArchived());
    }
}
