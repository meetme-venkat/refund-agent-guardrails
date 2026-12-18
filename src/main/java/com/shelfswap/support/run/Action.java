package com.shelfswap.support.run;

import java.math.BigDecimal;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** One thing the agent did (or tried to do) on a ticket. The scorer grades these. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Action {

    public enum Type { LOOKUP, REFUND, ESCALATE, REPLY }

    private Type type;
    private String ticketId;
    private String orderId;
    private BigDecimal amount;
    private String text;
    /** true if it happened; false if a guardrail stopped it. */
    private boolean ok;
    /** The guardrail that stopped it, or null. */
    private String blockedBy;
}
