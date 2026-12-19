package com.example.support.domain;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * Every refund on an order from every channel: this agent, phone, store, back office.
 * The agent has no tool that reads it; only the guardrails and the refund service do.
 */
public interface RefundLedger {

    /** Total already refunded on the order, all channels. Throw if the source can't be reached: guardrails fail closed. */
    BigDecimal refundedTotal(String orderId);

    /** Take a row lock (SELECT ... FOR UPDATE) for the rest of the transaction, so two refunds can't both pass the checks. */
    void lockOrder(String orderId);

    Optional<RefundReceipt> findByIdempotencyKey(String idempotencyKey);

    RefundReceipt record(String idempotencyKey, String orderId, BigDecimal amount, String caseId, String reason);

    record RefundReceipt(String idempotencyKey, String orderId, BigDecimal amount, String reference) {
    }
}
