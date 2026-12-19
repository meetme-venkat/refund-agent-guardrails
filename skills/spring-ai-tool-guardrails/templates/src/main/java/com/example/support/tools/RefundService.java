package com.example.support.tools;

import com.example.support.domain.CaseContext;
import com.example.support.domain.Order;
import com.example.support.domain.PaymentGateway;
import com.example.support.domain.RefundLedger;
import com.example.support.domain.RefundLedger.RefundReceipt;
import com.example.support.guardrail.Block;
import com.example.support.guardrail.GuardrailAudit;
import com.example.support.guardrail.RefundGuard;
import java.math.BigDecimal;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Check and act in one transaction under a row lock, with an idempotency key, so a retry or a parallel
 * agent run can't pay twice between the check and the payment.
 */
@Service
public class RefundService {

    private final RefundLedger ledger;
    private final RefundGuard guard;
    private final PaymentGateway payments;
    private final GuardrailAudit audit;

    public RefundService(RefundLedger ledger, RefundGuard guard, PaymentGateway payments, GuardrailAudit audit) {
        this.ledger = ledger;
        this.guard = guard;
        this.payments = payments;
        this.audit = audit;
    }

    public sealed interface Outcome {
        record Refunded(RefundReceipt receipt, boolean replay) implements Outcome { }
        record Blocked(Block block) implements Outcome { }
    }

    @Transactional
    public Outcome refund(CaseContext ctx, Order order, BigDecimal amount, String reason) {
        String key = ctx.caseId() + ":" + order.orderId();
        Optional<RefundReceipt> earlier = ledger.findByIdempotencyKey(key);
        if (earlier.isPresent()) {
            return new Outcome.Refunded(earlier.get(), true); // same case, same order: report the first result
        }

        ledger.lockOrder(order.orderId());
        Optional<Block> block = guard.checkRefund(ctx, order, amount);
        if (block.isPresent()) {
            audit.blocked("refund", ctx.caseId(), order.orderId(), amount, block.get());
            return new Outcome.Blocked(block.get());
        }
        String reference = payments.refund(order.orderId(), amount, key);
        RefundReceipt receipt = ledger.record(key, order.orderId(), amount, ctx.caseId(), reason);
        audit.allowed("refund", ctx.caseId(), order.orderId(), amount);
        return new Outcome.Refunded(new RefundReceipt(key, order.orderId(), amount, reference), false);
    }
}
