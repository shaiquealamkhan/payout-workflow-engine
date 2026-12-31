package com.payout.payout_workflow_engine.domain;

import java.math.BigDecimal;

public record PayoutPayload(
        String merchantId,
        BigDecimal amount,
        String currency,
        String destinationAccount
) {
    public PayoutPayload {
        if(merchantId == null || merchantId.isBlank()) {
            throw new IllegalArgumentException("merchantId must not be blank");
        }
        if(amount == null || amount.compareTo(BigDecimal.ZERO) <=0) {
            throw new IllegalArgumentException("amount must be greater than zero");
        }
        if(currency == null || currency.isBlank()) {
            throw new IllegalArgumentException("currency must not be blank");
        }
        if(destinationAccount == null || destinationAccount.isBlank()) {
            throw new IllegalArgumentException("destinationAccount must not be blank");
        }
    }
}
