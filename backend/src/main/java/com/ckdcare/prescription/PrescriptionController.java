package com.ckdcare.prescription;

import com.ckdcare.prescription.PrescriptionDtos.DrugDto;
import com.ckdcare.prescription.PrescriptionDtos.FrequencyOption;
import com.ckdcare.prescription.PrescriptionDtos.PrescriptionDto;
import com.ckdcare.prescription.PrescriptionDtos.PrescriptionRequest;
import com.ckdcare.prescription.PrescriptionDtos.QueueEntry;
import com.ckdcare.prescription.PrescriptionDtos.ReturnRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

@RestController
public class PrescriptionController {

    private final PrescriptionService service;
    private final DrugRepository drugs;

    public PrescriptionController(PrescriptionService service, DrugRepository drugs) {
        this.service = service;
        this.drugs = drugs;
    }

    @GetMapping("/api/visits/{visitId}/prescription")
    ResponseEntity<PrescriptionDto> forVisit(@PathVariable Long visitId) {
        return service.forVisit(visitId).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PutMapping("/api/visits/{visitId}/prescription")
    PrescriptionDto saveDraft(@PathVariable Long visitId, @Valid @RequestBody PrescriptionRequest req) {
        return service.saveDraft(visitId, req);
    }

    @GetMapping("/api/prescriptions")
    List<QueueEntry> queue(@RequestParam(defaultValue = "review") String scope) {
        return service.queue(scope);
    }

    @GetMapping("/api/prescriptions/{id}")
    PrescriptionDto get(@PathVariable Long id) {
        return service.get(id);
    }

    @PostMapping("/api/prescriptions/{id}/submit")
    PrescriptionDto submit(@PathVariable Long id) {
        return service.submit(id);
    }

    @PostMapping("/api/prescriptions/{id}/approve")
    PrescriptionDto approve(@PathVariable Long id) {
        return service.approve(id);
    }

    @PostMapping("/api/prescriptions/{id}/return")
    PrescriptionDto returnToAuthor(@PathVariable Long id, @Valid @RequestBody ReturnRequest req) {
        return service.returnToAuthor(id, req.note());
    }

    @GetMapping("/api/drugs")
    Map<String, Object> catalog() {
        List<DrugDto> list = drugs.findByActiveTrueOrderByDrugClassAscNameAsc().stream().map(PrescriptionDtos::drug).toList();
        List<FrequencyOption> frequencies = Arrays.stream(PrescriptionItem.Frequency.values())
                .map(f -> new FrequencyOption(f, f.label())).toList();
        return Map.of("drugs", list, "frequencies", frequencies);
    }
}
