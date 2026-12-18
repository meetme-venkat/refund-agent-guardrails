package com.shelfswap.support.agent;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** What one ticket cost in AI tokens, and the agent's final words. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TicketResult {
    private String ticketId;
    private long inputTokens;
    private long outputTokens;
    private String finalMessage;
}
