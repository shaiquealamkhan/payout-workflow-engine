package com.payout.payout_workflow_engine.api;

import com.payout.payout_workflow_engine.domain.Job;
import com.payout.payout_workflow_engine.service.PayoutJobService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/jobs")
public class PayoutController {

    private final PayoutJobService payoutJobService;

    public PayoutController(PayoutJobService payoutJobService) {
        this.payoutJobService = payoutJobService;
    }

    @PostMapping
    public ResponseEntity<JobResponse> submitJob(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestBody CreateJobRequest  request
    ) {
        Job savedJob = payoutJobService.submitJob(idempotencyKey, request);
        return ResponseEntity.accepted().body(JobResponse.from(savedJob));
    }

    @GetMapping("/{id}")
    public ResponseEntity<JobResponse> getJob(@PathVariable UUID id) {
        return payoutJobService.getJob(id)
                .map(JobResponse::from)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity handleValidationError(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
    }
}
