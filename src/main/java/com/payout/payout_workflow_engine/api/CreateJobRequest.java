package com.payout.payout_workflow_engine.api;

import java.math.BigDecimal;

public record CreateJobRequest(
        String tenantId,
        String merchantId,
        BigDecimal amount,
        String currency,
        String destinationAccount
) {
}
