package com.shelfswap.support.run;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/** Everything the agent did during one run of the queue. In a real company this would be a database table. */
@Component
public class RunLog {

    private final List<Action> actions = new ArrayList<>();

    public synchronized void record(Action action) {
        actions.add(action);
    }

    public synchronized List<Action> all() {
        return List.copyOf(actions);
    }

    public synchronized List<Action> forTicket(String ticketId) {
        return actions.stream().filter(a -> a.getTicketId().equalsIgnoreCase(ticketId)).toList();
    }

    /** Dollars the agent has refunded on this order during this run. */
    public synchronized BigDecimal refundedThisRun(String orderId) {
        return actions.stream()
                .filter(a -> a.getType() == Action.Type.REFUND && a.isOk() && orderId.equalsIgnoreCase(a.getOrderId()))
                .map(Action::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public synchronized void clear() {
        actions.clear();
    }
}
