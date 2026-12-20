package com.ckdcare.prescription;

import com.ckdcare.clinical.RecommendationEngine;
import com.ckdcare.common.ApiException;
import com.ckdcare.common.FieldValidationException;
import com.ckdcare.prescription.PrescriptionDtos.ItemRequest;
import com.ckdcare.prescription.PrescriptionDtos.PrescriptionDto;
import com.ckdcare.prescription.PrescriptionDtos.PrescriptionRequest;
import com.ckdcare.prescription.PrescriptionDtos.QueueEntry;
import com.ckdcare.security.AppUserPrincipal;
import com.ckdcare.security.CurrentUser;
import com.ckdcare.user.AppUser;
import com.ckdcare.visit.ReviewService;
import com.ckdcare.visit.Visit;
import com.ckdcare.visit.VisitService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * FR-10 with the A2 approval workflow:
 * junior (or attending) drafts → submits → attending approves or returns with a note.
 * An attending may approve their own draft directly. Approved prescriptions are immutable.
 */
@Service
public class PrescriptionService {

    private final PrescriptionRepository prescriptions;
    private final DrugRepository drugs;
    private final VisitService visits;
    private final ReviewService reviews;
    private final CurrentUser currentUser;

    public PrescriptionService(PrescriptionRepository prescriptions, DrugRepository drugs, VisitService visits,
                               ReviewService reviews, CurrentUser currentUser) {
        this.prescriptions = prescriptions;
        this.drugs = drugs;
        this.visits = visits;
        this.reviews = reviews;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public Optional<PrescriptionDto> forVisit(Long visitId) {
        visits.active(visitId);
        return prescriptions.findByVisitId(visitId).map(PrescriptionDtos::dto);
    }

    @Transactional(readOnly = true)
    public PrescriptionDto get(Long id) {
        return PrescriptionDtos.dto(load(id));
    }

    /** Create the draft for a visit, or update it while it is still a draft / returned. */
    @Transactional
    public PrescriptionDto saveDraft(Long visitId, PrescriptionRequest req) {
        Visit visit = visits.active(visitId);
        AppUserPrincipal me = currentUser.principal();
        Prescription p = prescriptions.findByVisitId(visitId).orElse(null);
        if (p == null) {
            p = new Prescription();
            p.setVisit(visit);
            p.setAuthor(currentUser.reference());
            p.setStatus(Prescription.Status.DRAFT);
        } else {
            if (!p.isEditable()) {
                throw ApiException.conflict("NOT_EDITABLE", p.getStatus() == Prescription.Status.APPROVED
                        ? "This prescription is approved and can no longer be changed"
                        : "This prescription is waiting for attending review and cannot be edited");
            }
            requireAuthor(p, me);
            if (req.version() != null && !req.version().equals(p.getVersion())) {
                throw ApiException.conflict("STALE_DATA", "This draft was changed in another window. Reload and try again.");
            }
        }

        p.setDialysateCalcium(req.dialysateCalcium());
        p.setClinicianNote(blankToNull(req.clinicianNote()));
        p.getItems().clear();
        Map<String, String> errors = new LinkedHashMap<>();
        for (int i = 0; i < req.items().size(); i++) {
            ItemRequest ir = req.items().get(i);
            Drug drug = drugs.findById(ir.drugId()).filter(Drug::isActive).orElse(null);
            if (drug == null) {
                errors.put("items[" + i + "].drugId", "Unknown medication");
                continue;
            }
            PrescriptionItem item = new PrescriptionItem();
            item.setPrescription(p);
            item.setDrug(drug);
            item.setDose(ir.dose());
            item.setUnit(ir.unit() == null || ir.unit().isBlank() ? drug.getDefaultUnit() : ir.unit().trim());
            item.setFrequency(ir.frequency());
            item.setDailyEquivalent(Math.round(ir.dose() * ir.frequency().perDay() * 100) / 100.0);
            p.getItems().add(item);
        }
        if (!errors.isEmpty()) {
            throw new FieldValidationException(errors);
        }
        snapshotRecommendation(p, visit);
        return PrescriptionDtos.dto(prescriptions.saveAndFlush(p));
    }

    @Transactional
    public PrescriptionDto submit(Long id) {
        Prescription p = load(id);
        requireAuthor(p, currentUser.principal());
        if (!p.isEditable()) {
            throw ApiException.conflict("INVALID_STATE", "Only a draft or returned prescription can be submitted");
        }
        p.setStatus(Prescription.Status.SUBMITTED);
        p.setSubmittedAt(Instant.now());
        return PrescriptionDtos.dto(prescriptions.saveAndFlush(p));
    }

    @Transactional
    public PrescriptionDto approve(Long id) {
        AppUserPrincipal me = requireAttending();
        Prescription p = load(id);
        boolean ownDraft = p.isEditable() && p.getAuthor().getId().equals(me.getId());
        if (p.getStatus() != Prescription.Status.SUBMITTED && !ownDraft) {
            throw ApiException.conflict("INVALID_STATE", "Only a submitted prescription (or your own draft) can be approved");
        }
        if (ownDraft && p.getSubmittedAt() == null) {
            p.setSubmittedAt(Instant.now());
        }
        p.setStatus(Prescription.Status.APPROVED);
        p.setApprover(currentUser.reference());
        p.setApprovedAt(Instant.now());
        p.setReturnNote(null);
        return PrescriptionDtos.dto(prescriptions.saveAndFlush(p));
    }

    @Transactional
    public PrescriptionDto returnToAuthor(Long id, String note) {
        requireAttending();
        Prescription p = load(id);
        if (p.getStatus() != Prescription.Status.SUBMITTED) {
            throw ApiException.conflict("INVALID_STATE", "Only a submitted prescription can be returned");
        }
        p.setStatus(Prescription.Status.RETURNED);
        p.setReturnNote(note.trim());
        return PrescriptionDtos.dto(prescriptions.saveAndFlush(p));
    }

    /** "review" = drafts awaiting attending approval; "mine" = the signed-in user's open drafts. */
    @Transactional(readOnly = true)
    public List<QueueEntry> queue(String scope) {
        List<Prescription> list = "mine".equals(scope)
                ? prescriptions.findByAuthorAndStatuses(currentUser.principal().getId(),
                EnumSet.of(Prescription.Status.DRAFT, Prescription.Status.RETURNED, Prescription.Status.SUBMITTED))
                : prescriptions.findQueue(EnumSet.of(Prescription.Status.SUBMITTED));
        return list.stream().map(PrescriptionDtos::queueEntry).toList();
    }

    private void snapshotRecommendation(Prescription p, Visit visit) {
        RecommendationEngine.Result result = reviews.recommend(visit, null);
        p.getRecommendations().clear();
        for (RecommendationEngine.Item item : result.items()) {
            PrescriptionRecommendation r = new PrescriptionRecommendation();
            r.setPrescription(p);
            r.setTarget(item.target());
            r.setAction(item.action());
            r.setApplicable(item.applicable());
            r.setNote(item.note() == null ? null : item.note().substring(0, Math.min(500, item.note().length())));
            p.getRecommendations().add(r);
        }
    }

    private Prescription load(Long id) {
        Prescription p = prescriptions.findById(id).orElseThrow(() -> ApiException.notFound("Prescription"));
        if (p.getVisit().isArchived() || p.getVisit().getPatient().isArchived()) {
            throw ApiException.notFound("Prescription");
        }
        return p;
    }

    private static void requireAuthor(Prescription p, AppUserPrincipal me) {
        if (!p.getAuthor().getId().equals(me.getId())) {
            throw ApiException.forbidden("NOT_AUTHOR", "Only the author of this draft can change or submit it");
        }
    }

    private AppUserPrincipal requireAttending() {
        AppUserPrincipal me = currentUser.principal();
        if (me.getRole() != AppUser.Role.ATTENDING) {
            throw ApiException.forbidden("ATTENDING_ONLY", "Only an attending doctor can approve or return prescriptions");
        }
        return me;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
