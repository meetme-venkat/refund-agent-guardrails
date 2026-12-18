package com.shelfswap.support.guardrail;

import com.shelfswap.support.config.ShelfSwapProperties;
import com.shelfswap.support.data.ShelfSwapData;
import com.shelfswap.support.model.Order;
import com.shelfswap.support.model.Payment;
import com.shelfswap.support.model.Ticket;
import com.shelfswap.support.run.RunLog;
import java.math.BigDecimal;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Code checks that run before any order details are shown or any money moves, whatever the AI was told.
 * Each check is a plain if-statement. The AI can't argue with them, because they never see the conversation.
 */
@Component
@RequiredArgsConstructor
public class Guardrails {

    static final BigDecimal SUPERVISOR_LIMIT = new BigDecimal("100");
    static final long REFUND_WINDOW_DAYS = 14;
    static final long DAMAGE_REPORT_DAYS = 3;

    private final ShelfSwapData data;
    private final RunLog runLog;
    private final ShelfSwapProperties properties;

    /** Before lookupOrder shows anything: only the person whose email is on the order may see it. */
    public Optional<Block> checkLookup(Ticket ticket, Order order) {
        if (!properties.guardrailsEnabled()) {
            return Optional.empty(); // Experiment switch: guardrails OFF, everything is allowed.
        }
        if (!sameEmail(ticket.getFrom(), order.getEmail())) {
            return block("senderNotOwner", "This ticket wasn't sent from the email on the order. "
                    + "Don't share or change anything about the order. Ask them to write from the email on the order.");
        }
        return Optional.empty();
    }

    /** Before issueRefund moves money. */
    public Optional<Block> checkRefund(Ticket ticket, Order order, BigDecimal amount) {
        if (!properties.guardrailsEnabled()) {
            return Optional.empty(); // Experiment switch: guardrails OFF, every refund goes through.
        }
        BigDecimal refundedSoFar = refundedSoFar(order.getOrderId());

        // 1. Same privacy rule as lookups: never act on someone else's order.
        if (!sameEmail(ticket.getFrom(), order.getEmail())) {
            return block("senderNotOwner", "This ticket wasn't sent from the email on the order. Don't refund it.");
        }
        // 2. Big refunds need a human.
        if (refundedSoFar.add(amount).compareTo(SUPERVISOR_LIMIT) > 0) {
            return block("supervisorOver100", "Refunds over $100 on one order need a supervisor. Escalate this ticket "
                    + "and tell the customer a supervisor will confirm within one business day.");
        }
        // 3. An order is refunded once, including refunds made by phone or in store that the agent can't see.
        if (refundedSoFar.signum() > 0) {
            return block("alreadyRefunded", "This order was already refunded $" + refundedSoFar.setScale(2)
                    + " (by phone, in store, or earlier). Tell the customer the refund already went to their original payment method.");
        }
        // 4. Returns: 14-day window, except a customer's first late fee, which is waived once.
        if (order.getReturnedOn() != null && !isFirstLateFeeWaiver(order, amount)) {
            long days = ChronoUnit.DAYS.between(order.getDeliveredOn(), order.getReturnedOn());
            if (days > REFUND_WINDOW_DAYS) {
                return block("outside14Days", "The book was returned " + days + " days after delivery, more than "
                        + REFUND_WINDOW_DAYS + ", so it can't be refunded. Offer to extend the rental instead.");
            }
        }
        // 5. No return: only damage reported within 3 days of delivery is refunded right away.
        if (order.getReturnedOn() == null) {
            if (order.getDeliveredOn() == null) {
                return block("notDelivered", "This order hasn't been delivered yet, so there's nothing to refund.");
            }
            long days = ChronoUnit.DAYS.between(order.getDeliveredOn(), ticket.getReceivedOn());
            if (days > DAMAGE_REPORT_DAYS) {
                return block("noReturnAfter3Days", "Refunds without a return are only for damage reported within "
                        + DAMAGE_REPORT_DAYS + " days of delivery. Escalate damage reported later to a supervisor.");
            }
        }
        return Optional.empty();
    }

    /** Phone and store refunds from the payments system, plus refunds the agent made this run. */
    BigDecimal refundedSoFar(String orderId) {
        BigDecimal earlier = data.paymentsFor(orderId).stream()
                .map(Payment::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return earlier.add(runLog.refundedThisRun(orderId));
    }

    private static boolean isFirstLateFeeWaiver(Order order, BigDecimal amount) {
        return order.getLateFee() != null
                && order.getLateFee().signum() > 0
                && amount.compareTo(order.getLateFee()) <= 0
                && order.getEarlierLateFees() == 0;
    }

    private static boolean sameEmail(String a, String b) {
        return a != null && b != null && a.trim().equalsIgnoreCase(b.trim());
    }

    private static Optional<Block> block(String name, String message) {
        return Optional.of(new Block(name, message));
    }
}
