package com.payout.payout_workflow_engine.domain;

import java.util.Set;

public enum JobStatus {
    PENDING,
    CLAIMED,
    RUNNING,
    RETRYABLE_FAILURE,
    SUCCEEDED,
    DEAD_LETTER;

    public boolean isTerminal() {
        return this == SUCCEEDED || this == DEAD_LETTER;
    }

    public boolean canTransitionTo(JobStatus target) {
        return switch(this) {
            case PENDING -> target == CLAIMED;
            case CLAIMED -> Set.of(RUNNING, RETRYABLE_FAILURE, DEAD_LETTER).contains(target);
            case RUNNING -> Set.of(SUCCEEDED, RETRYABLE_FAILURE, DEAD_LETTER).contains(target);
            case RETRYABLE_FAILURE -> target == CLAIMED;
            case SUCCEEDED, DEAD_LETTER -> false;
        };
    }
}
