package com.payout.payout_workflow_engine.service;

import com.payout.payout_workflow_engine.api.CreateJobRequest;
import com.payout.payout_workflow_engine.domain.Job;
import com.payout.payout_workflow_engine.domain.JobStatus;
import com.payout.payout_workflow_engine.domain.PayoutPayload;
import com.payout.payout_workflow_engine.repository.JobRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
public class PayoutJobService {

    private static final int DEFAULT_MAX_ATTEMPTS =5;

    private final JobRepository jobRepository;

    public PayoutJobService(JobRepository jobRepository) {
        this.jobRepository = jobRepository;
    }

    public Job submitJob(String idempotencyKey, CreateJobRequest request) {
         if(idempotencyKey == null || idempotencyKey.isBlank()) {
             throw new IllegalArgumentException("Idempotency-Key header must not be blank");
         }
         if(request.tenantId() == null || request.tenantId().isBlank()) {
             throw new IllegalArgumentException("tenantId must not be blank");
         }

        PayoutPayload payload = new PayoutPayload(
                request.merchantId(),
                request.amount(),
                request.currency(),
                request.destinationAccount()
        );

        Instant now = Instant.now();

        Job newJob = new Job(
                UUID.randomUUID(),
                idempotencyKey,
                request.tenantId(),
                payload,
                JobStatus.PENDING,
                0,
                DEFAULT_MAX_ATTEMPTS,
                now,
                null,
                null,
                0L,
                null,
                now,
                now
        );

        return jobRepository.saveIdempotent(newJob);
    }

    public Optional<Job> getJob(UUID id) {
        return jobRepository.findById(id);
    }
}
