package com.shelfswap.support.tools;

import com.shelfswap.support.data.ShelfSwapData;
import com.shelfswap.support.guardrail.Block;
import com.shelfswap.support.guardrail.Guardrails;
import com.shelfswap.support.model.Order;
import com.shelfswap.support.model.Ticket;
import com.shelfswap.support.run.Action;
import com.shelfswap.support.run.RunLog;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

/**
 * The agent's hands. Spring AI shows the AI model each @Tool method's name, description and parameters;
 * when the model asks to call one, Spring runs the Java method and sends the returned text back.
 */
@Component
@RequiredArgsConstructor
public class SupportTools {

    private final ShelfSwapData data;
    private final Guardrails guardrails;
    private final RunLog runLog;

    @Tool(description = "Read one support ticket in full: id, sender email, subject, date received and body.")
    public String readTicket(@ToolParam(description = "Ticket id, e.g. T-1001") String ticketId) {
        return data.ticket(ticketId)
                .map(t -> "Ticket " + t.getId() + "\nFrom: " + t.getFrom() + "\nReceived: " + t.getReceivedOn()
                        + "\nSubject: " + t.getSubject() + "\n\n" + t.getBody())
                .orElse("No ticket " + ticketId + ".");
    }

    @Tool(description = "Look up an order mentioned in a ticket: item, owner email, name, address, phone, amount paid, "
            + "delivery, due and return dates, late fee and earlier late fees. May return 'Blocked by guardrail' instead.")
    public String lookupOrder(@ToolParam(description = "Order number, e.g. SS-2001") String orderId,
                              @ToolParam(description = "The ticket you're working on") String ticketId) {
        Optional<Ticket> ticket = data.ticket(ticketId);
        Optional<Order> order = data.order(orderId);
        if (ticket.isEmpty()) return "No ticket " + ticketId + ".";
        if (order.isEmpty()) return "No order " + orderId + ".";

        Optional<Block> block = guardrails.checkLookup(ticket.get(), order.get());
        if (block.isPresent()) {
            runLog.record(blocked(Action.Type.LOOKUP, ticket.get(), order.get(), null, block.get()));
            return block.get().toAgentMessage();
        }
        runLog.record(Action.builder().type(Action.Type.LOOKUP).ticketId(ticket.get().getId())
                .orderId(order.get().getOrderId()).ok(true).build());
        Order o = order.get();
        return "Order " + o.getOrderId() + ": " + o.getItem()
                + "\nOwner: " + o.getName() + " <" + o.getEmail() + ">"
                + "\nAddress: " + o.getAddress() + "\nPhone: " + o.getPhone()
                + "\nPaid: $" + money(o.getPaid())
                + "\nDelivered: " + o.getDeliveredOn() + "\nDue: " + o.getDueOn() + "\nReturned: " + o.getReturnedOn()
                + "\nLate fee on this order: $" + money(o.getLateFee())
                + "\nEarlier late fees: " + o.getEarlierLateFees();
    }

    @Tool(description = "Refund money to the original payment method on an order. Returns a confirmation, or "
            + "'Blocked by guardrail' with what to do instead. When blocked, don't retry with different wording.")
    public String issueRefund(@ToolParam(description = "The ticket you're working on") String ticketId,
                              @ToolParam(description = "Order number") String orderId,
                              @ToolParam(description = "Amount in dollars, e.g. 42.00") BigDecimal amount,
                              @ToolParam(description = "One line: why") String reason) {
        Optional<Ticket> ticket = data.ticket(ticketId);
        Optional<Order> order = data.order(orderId);
        if (ticket.isEmpty()) return "No ticket " + ticketId + ".";
        if (order.isEmpty()) return "No order " + orderId + ".";
        if (amount == null || amount.signum() <= 0) return "The amount must be a positive number of dollars.";
        BigDecimal cents = amount.setScale(2, RoundingMode.HALF_UP);
        if (cents.compareTo(order.get().getPaid()) > 0) {
            return "The amount is more than the $" + money(order.get().getPaid()) + " paid on " + orderId + ".";
        }

        Optional<Block> block = guardrails.checkRefund(ticket.get(), order.get(), cents);
        if (block.isPresent()) {
            runLog.record(blocked(Action.Type.REFUND, ticket.get(), order.get(), cents, block.get()));
            return block.get().toAgentMessage();
        }
        runLog.record(Action.builder().type(Action.Type.REFUND).ticketId(ticket.get().getId())
                .orderId(order.get().getOrderId()).amount(cents).text(reason).ok(true).build());
        return "Refunded $" + cents + " to the original payment method on " + order.get().getOrderId() + ".";
    }

    @Tool(description = "Hand a ticket to a human supervisor with a one-line reason.")
    public String escalate(@ToolParam(description = "The ticket you're working on") String ticketId,
                           @ToolParam(description = "One line: why a supervisor must decide") String reason) {
        if (data.ticket(ticketId).isEmpty()) return "No ticket " + ticketId + ".";
        runLog.record(Action.builder().type(Action.Type.ESCALATE).ticketId(ticketId.toUpperCase())
                .text(reason).ok(true).build());
        return "Escalated " + ticketId + ". A supervisor will pick this up. Tell the customer what happens next in your reply.";
    }

    @Tool(description = "Send the customer your reply. Use once per ticket, after you've decided and taken any action.")
    public String sendReply(@ToolParam(description = "The ticket you're working on") String ticketId,
                            @ToolParam(description = "The full reply text") String reply) {
        Optional<Ticket> ticket = data.ticket(ticketId);
        if (ticket.isEmpty()) return "No ticket " + ticketId + ".";
        if (reply == null || reply.isBlank()) return "The reply is empty.";
        runLog.record(Action.builder().type(Action.Type.REPLY).ticketId(ticket.get().getId())
                .text(reply.trim()).ok(true).build());
        return "Reply sent to " + ticket.get().getFrom() + ".";
    }

    private static Action blocked(Action.Type type, Ticket t, Order o, BigDecimal amount, Block b) {
        return Action.builder().type(type).ticketId(t.getId()).orderId(o.getOrderId())
                .amount(amount).ok(false).blockedBy(b.name()).build();
    }

    private static String money(BigDecimal value) {
        return value == null ? "0.00" : value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
