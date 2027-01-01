package com.payout.payout_workflow_engine.api;

import com.payout.payout_workflow_engine.domain.Job;
import com.payout.payout_workflow_engine.domain.JobStatus;
import com.payout.payout_workflow_engine.domain.PayoutPayload;

import java.time.Instant;
import java.util.UUID;

public record JobResponse(
        UUID id,
        String idempotencyKey,
        String tenantId,
        PayoutPayload payload,
        JobStatus status,
        int attemptCount,
        int maxAttempts,
        Instant nextRunAt,
        Instant createdAt
) {
    public static JobResponse from(Job job) {
        return new JobResponse(
                job.id(),
                job.idempotencyKey(),
                job.tenantId(),
                job.payload(),
                job.status(),
                job.attemptCount(),
                job.maxAttempts(),
                job.nextRunAt(),
                job.createdAt()
        );
    }
}
