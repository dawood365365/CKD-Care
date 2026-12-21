package com.ckdcare.overview;

import com.ckdcare.patient.Patient;
import com.ckdcare.patient.PatientRepository;
import com.ckdcare.prescription.Prescription;
import com.ckdcare.prescription.PrescriptionRepository;
import com.ckdcare.security.AppUserPrincipal;
import com.ckdcare.security.CurrentUser;
import com.ckdcare.user.AppUser;
import com.ckdcare.user.AppUserRepository;
import com.ckdcare.visit.Visit;
import com.ckdcare.visit.VisitRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** FR-13: role-aware dashboard ("Overview" in the A2 design). */
@RestController
public class OverviewController {

    private final PatientRepository patients;
    private final VisitRepository visits;
    private final PrescriptionRepository prescriptions;
    private final AppUserRepository users;
    private final CurrentUser currentUser;

    public OverviewController(PatientRepository patients, VisitRepository visits, PrescriptionRepository prescriptions,
                              AppUserRepository users, CurrentUser currentUser) {
        this.patients = patients;
        this.visits = visits;
        this.prescriptions = prescriptions;
        this.users = users;
        this.currentUser = currentUser;
    }

    public record RecentPatient(Long id, String mrn, String fullName, LocalDate lastVisitDate, Integer group) {
    }

    public record Overview(long patients, long visitsLast30Days, long awaitingApproval, long myOpenDrafts,
                           long pendingAccounts, List<RecentPatient> recentPatients) {
    }

    @GetMapping("/api/overview")
    @Transactional(readOnly = true)
    public Overview overview() {
        AppUserPrincipal me = currentUser.principal();
        boolean admin = me.getRole() == AppUser.Role.ADMIN;
        long pendingAccounts = admin ? users.countByStatus(AppUser.Status.PENDING) : 0;
        if (admin) {
            return new Overview(patients.countByArchivedFalse(), visits.countByArchivedFalseAndVisitDateGreaterThanEqual(
                    LocalDate.now().minusDays(30)), 0, 0, pendingAccounts, List.of());
        }

        Map<Long, RecentPatient> recent = new LinkedHashMap<>();
        for (Visit v : visits.findAll(PageRequest.of(0, 50, Sort.by(Sort.Direction.DESC, "createdAt")))) {
            Patient p = v.getPatient();
            if (v.isArchived() || p.isArchived() || recent.containsKey(p.getId())) {
                continue;
            }
            recent.put(p.getId(), new RecentPatient(p.getId(), p.getMrn(), p.getFullName(), v.getVisitDate(), v.getPatientGroup()));
            if (recent.size() == 6) {
                break;
            }
        }
        long myOpen = prescriptions.findByAuthorAndStatuses(me.getId(),
                EnumSet.of(Prescription.Status.DRAFT, Prescription.Status.RETURNED)).size();
        return new Overview(
                patients.countByArchivedFalse(),
                visits.countByArchivedFalseAndVisitDateGreaterThanEqual(LocalDate.now().minusDays(30)),
                prescriptions.countByStatus(Prescription.Status.SUBMITTED),
                myOpen,
                0,
                List.copyOf(recent.values()));
    }

    @GetMapping("/api/health")
    Map<String, String> health() {
        return Map.of("status", "UP");
    }
}
