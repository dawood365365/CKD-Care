package com.ckdcare.visit;

import com.ckdcare.visit.VisitDtos.CurrentTreatmentRequest;
import com.ckdcare.visit.VisitDtos.ReusableResponse;
import com.ckdcare.visit.VisitDtos.ReviewResponse;
import com.ckdcare.visit.VisitDtos.VisitDto;
import com.ckdcare.visit.VisitDtos.VisitRequest;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
public class VisitController {

    private final VisitService visits;
    private final ReviewService reviews;

    public VisitController(VisitService visits, ReviewService reviews) {
        this.visits = visits;
        this.reviews = reviews;
    }

    @GetMapping("/api/patients/{patientId}/visits")
    List<VisitDto> history(@PathVariable Long patientId) {
        return visits.history(patientId);
    }

    @GetMapping("/api/patients/{patientId}/visits/reusable")
    ReusableResponse reusable(@PathVariable Long patientId,
                              @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate visitDate) {
        return visits.reusable(patientId, visitDate);
    }

    @PostMapping("/api/patients/{patientId}/visits")
    @ResponseStatus(HttpStatus.CREATED)
    VisitDto create(@PathVariable Long patientId, @Valid @RequestBody VisitRequest req) {
        return visits.create(patientId, req);
    }

    @GetMapping("/api/visits/{visitId}")
    VisitDto get(@PathVariable Long visitId) {
        return visits.get(visitId);
    }

    @PutMapping("/api/visits/{visitId}")
    VisitDto update(@PathVariable Long visitId, @Valid @RequestBody VisitRequest req) {
        return visits.update(visitId, req);
    }

    /** Review with the current treatment taken from the last approved prescription. */
    @GetMapping("/api/visits/{visitId}/review")
    ReviewResponse review(@PathVariable Long visitId) {
        return reviews.review(visitId, null);
    }

    /** Review again after the clinician corrected the current-treatment answers (Protocol 2). */
    @PostMapping("/api/visits/{visitId}/review")
    ReviewResponse reviewWithTreatment(@PathVariable Long visitId, @RequestBody CurrentTreatmentRequest current) {
        return reviews.review(visitId, current.toDomain());
    }
}
