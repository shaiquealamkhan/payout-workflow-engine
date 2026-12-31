package com.payout.payout_workflow_engine.domain;

import java.time.Instant;
import java.util.UUID;

public record JobAttempt(
        UUID id,
        UUID jobId,
        int attemptNumber,
        long fencingToken,
        String workerId,
        AttemptStatus status,
        String errorMessage,
        Instant startedAt,
        Instant finishedAt
) {

}
