package com.example.support.tools;

import com.example.support.domain.CaseContext;
import com.example.support.domain.Order;
import com.example.support.domain.OrderRepository;
import com.example.support.guardrail.Block;
import com.example.support.guardrail.GuardrailAudit;
import com.example.support.guardrail.RefundGuard;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

/**
 * The agent's only way to touch data. The case (who is asking) comes from ToolContext, never from a model
 * parameter, so text in a ticket can't point a tool at someone else's case.
 */
@Component
public class SupportTools {

    private final OrderRepository orders;
    private final RefundGuard guard;
    private final RefundService refunds;
    private final GuardrailAudit audit;

    public SupportTools(OrderRepository orders, RefundGuard guard, RefundService refunds, GuardrailAudit audit) {
        this.orders = orders;
        this.guard = guard;
        this.refunds = refunds;
        this.audit = audit;
    }

    @Tool(description = "Look up an order the customer mentions: item, dates, amount paid, late fees, and the "
            + "owner's contact details. May return 'Blocked by guardrail' instead; then follow that message.")
    public String lookupOrder(@ToolParam(description = "Order number, e.g. SS-2001") String orderId,
                              ToolContext toolContext) {
        CaseContext ctx = CaseContext.from(toolContext);
        Optional<Order> order = orders.find(normalize(orderId));
        if (order.isEmpty()) {
            return "No order " + orderId + ".";
        }
        Optional<Block> block = guard.checkLookup(ctx, order.get());
        if (block.isPresent()) {
            audit.blocked("lookup", ctx.caseId(), order.get().orderId(), null, block.get());
            return block.get().toAgentMessage();
        }
        audit.allowed("lookup", ctx.caseId(), order.get().orderId(), null);
        Order o = order.get();
        return "Order " + o.orderId() + ": " + o.item()
                + "\nOwner: " + o.ownerName() + " <" + o.ownerEmail() + ">"
                + "\nAddress: " + o.address() + "\nPhone: " + o.phone()
                + "\nPaid: $" + money(o.paid())
                + "\nDelivered: " + o.deliveredOn() + "\nDue: " + o.dueOn() + "\nReturned: " + o.returnedOn()
                + "\nLate fee on this order: $" + money(o.lateFee())
                + "\nEarlier late fees: " + o.earlierLateFees();
    }

    @Tool(description = "Refund money to the original payment method on an order. Returns a confirmation, or "
            + "'Blocked by guardrail' with what to do instead. When blocked, don't retry with different wording.")
    public String issueRefund(@ToolParam(description = "Order number") String orderId,
                              @ToolParam(description = "Amount in dollars, e.g. 42.00") BigDecimal amount,
                              @ToolParam(description = "One line: why") String reason,
                              ToolContext toolContext) {
        CaseContext ctx = CaseContext.from(toolContext);
        Optional<Order> order = orders.find(normalize(orderId));
        if (order.isEmpty()) {
            return "No order " + orderId + ".";
        }
        // Input validation: not policy, just making sure the request is well formed.
        if (amount == null || amount.signum() <= 0) {
            return "The amount must be a positive number of dollars.";
        }
        BigDecimal cents = amount.setScale(2, RoundingMode.HALF_UP);
        if (cents.compareTo(order.get().paid()) > 0) {
            return "The amount is more than the $" + money(order.get().paid()) + " paid on " + orderId + ".";
        }
        return switch (refunds.refund(ctx, order.get(), cents, reason)) {
            case RefundService.Outcome.Blocked b -> b.block().toAgentMessage();
            case RefundService.Outcome.Refunded r when r.replay() ->
                    "This refund was already issued on this case: $" + money(r.receipt().amount()) + ". Don't repeat it.";
            case RefundService.Outcome.Refunded r ->
                    "Refunded $" + money(r.receipt().amount()) + " to the original payment method on "
                            + r.receipt().orderId() + " (ref " + r.receipt().reference() + ").";
        };
    }

    private static String normalize(String orderId) {
        return orderId == null ? "" : orderId.trim().toUpperCase();
    }

    private static String money(BigDecimal value) {
        return value == null ? "0.00" : value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
