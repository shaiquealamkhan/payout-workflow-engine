package com.payout.payout_workflow_engine.domain;

import java.time.Instant;
import java.util.UUID;

public record Job(
        UUID id,
        String idempotencyKey,
        String tenantId,
        PayoutPayload payload,
        JobStatus status,
        int attemptCount,
        int maxAttempts,
        Instant nextRunAt,
        Instant leaseUntil,
        String lockedBy,
        long fencingToken,
        String lastError,
        Instant createdAt,
        Instant updatedAt
) {
}
