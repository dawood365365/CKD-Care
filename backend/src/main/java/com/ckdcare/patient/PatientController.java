package com.ckdcare.patient;

import com.ckdcare.patient.PatientDtos.PatientDetail;
import com.ckdcare.patient.PatientDtos.PatientRequest;
import com.ckdcare.patient.PatientDtos.PatientSummary;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/patients")
public class PatientController {

    private final PatientService patients;

    public PatientController(PatientService patients) {
        this.patients = patients;
    }

    @GetMapping
    List<PatientSummary> search(@RequestParam(name = "q", required = false) String query) {
        return patients.search(query);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    PatientDetail register(@Valid @RequestBody PatientRequest req) {
        return patients.register(req);
    }

    @GetMapping("/{id}")
    PatientDetail get(@PathVariable Long id) {
        return patients.get(id);
    }

    @PutMapping("/{id}")
    PatientDetail update(@PathVariable Long id, @Valid @RequestBody PatientRequest req) {
        return patients.update(id, req);
    }

    @ExceptionHandler(PatientService.DuplicatePatientException.class)
    ProblemDetail duplicate(PatientService.DuplicatePatientException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(ex.getStatus(), ex.getMessage());
        pd.setTitle(ex.getStatus().getReasonPhrase());
        pd.setProperty("code", ex.getCode());
        pd.setProperty("existingPatientId", ex.getExistingPatientId());
        return pd;
    }
}
