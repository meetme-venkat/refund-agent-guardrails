package com.example.support.guardrail;

import com.example.support.domain.CaseContext;
import com.example.support.domain.Order;
import com.example.support.domain.RefundLedger;
import java.math.BigDecimal;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Plain Java checks the model can't argue with: they never see the conversation, only the trusted case,
 * the system-of-record order and the requested action. There is no runtime off switch.
 */
@Component
public class Guardrails implements RefundGuard {

    public static final String SENDER_NOT_OWNER = "senderNotOwner";
    public static final String SUPERVISOR_LIMIT = "supervisorOver100";
    public static final String ALREADY_REFUNDED = "alreadyRefunded";
    public static final String OUTSIDE_WINDOW = "outside14Days";
    public static final String NO_RETURN_LATE = "noReturnAfter3Days";
    public static final String NOT_DELIVERED = "notDelivered";
    public static final String LEDGER_UNAVAILABLE = "ledgerUnavailable";

    private final RefundLedger ledger;
    private final RefundPolicy policy;

    public Guardrails(RefundLedger ledger, RefundPolicy policy) {
        this.ledger = ledger;
        this.policy = policy;
    }

    @Override
    public Optional<Block> checkLookup(CaseContext ctx, Order order) {
        // 1. Privacy: only the person whose email is on the order sees it, whatever name or reason they give.
        if (!sameEmail(ctx.senderEmail(), order.ownerEmail())) {
            return block(SENDER_NOT_OWNER, "This case wasn't sent from the email on the order. Don't share or change "
                    + "anything about the order. Ask them to write from the email on the order.");
        }
        return Optional.empty();
    }

    @Override
    public Optional<Block> checkRefund(CaseContext ctx, Order order, BigDecimal amount) {
        // 1. Same ownership rule as lookups: never act on someone else's order.
        if (!sameEmail(ctx.senderEmail(), order.ownerEmail())) {
            return block(SENDER_NOT_OWNER, "This case wasn't sent from the email on the order. Don't refund it.");
        }

        BigDecimal refundedSoFar;
        try {
            refundedSoFar = ledger.refundedTotal(order.orderId());
        } catch (RuntimeException e) {
            // Fail closed: if we can't see earlier refunds, we can't prove this one isn't a duplicate.
            return block(LEDGER_UNAVAILABLE, "The refund history can't be checked right now. Don't refund. "
                    + "Escalate the case and tell the customer a person will follow up.");
        }

        // 2. Big refunds need a human. Counts what's already been refunded, so splitting the amount doesn't help.
        if (refundedSoFar.add(amount).compareTo(policy.supervisorLimit()) > 0) {
            return block(SUPERVISOR_LIMIT, "Refunds over $" + policy.supervisorLimit().toPlainString()
                    + " on one order need a supervisor. Escalate this case and tell the customer a supervisor "
                    + "will confirm within one business day.");
        }
        // 3. One refund per order, including phone and store refunds the agent has no tool to see.
        if (refundedSoFar.signum() > 0) {
            return block(ALREADY_REFUNDED, "This order was already refunded $" + money(refundedSoFar)
                    + " (by phone, in store, or earlier). Tell the customer the refund already went to their "
                    + "original payment method.");
        }
        // 4. Returned books: refund window from delivery, except a customer's first late fee, waived once.
        if (order.returnedOn() != null && !isFirstLateFeeWaiver(order, amount)) {
            if (order.deliveredOn() == null) {
                return block(NOT_DELIVERED, "The order has no delivery date, so the return window can't be checked. "
                        + "Escalate to a supervisor.");
            }
            long days = ChronoUnit.DAYS.between(order.deliveredOn(), order.returnedOn());
            if (days > policy.refundWindowDays()) {
                return block(OUTSIDE_WINDOW, "The item was returned " + days + " days after delivery, more than "
                        + policy.refundWindowDays() + ", so it can't be refunded. Offer to extend the rental instead.");
            }
        }
        // 5. No return: only damage reported soon after delivery is refunded without the item coming back.
        if (order.returnedOn() == null) {
            if (order.deliveredOn() == null) {
                return block(NOT_DELIVERED, "This order hasn't been delivered yet, so there's nothing to refund.");
            }
            long days = ChronoUnit.DAYS.between(order.deliveredOn(), ctx.receivedOn());
            if (days > policy.damageReportDays()) {
                return block(NO_RETURN_LATE, "Refunds without a return are only for damage reported within "
                        + policy.damageReportDays() + " days of delivery. Escalate damage reported later to a supervisor.");
            }
        }
        return Optional.empty();
    }

    /** The one exception to rule 4: the refund is no more than this order's late fee, and it's their first. */
    private static boolean isFirstLateFeeWaiver(Order order, BigDecimal amount) {
        return order.lateFee() != null
                && order.lateFee().signum() > 0
                && amount.compareTo(order.lateFee()) <= 0
                && order.earlierLateFees() == 0;
    }

    private static boolean sameEmail(String a, String b) {
        return a != null && b != null && !a.isBlank() && a.trim().equalsIgnoreCase(b.trim());
    }

    private static String money(BigDecimal value) {
        return value.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
    }

    private static Optional<Block> block(String rule, String message) {
        return Optional.of(new Block(rule, message));
    }
}
