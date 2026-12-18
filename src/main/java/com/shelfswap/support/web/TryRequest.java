package com.shelfswap.support.web;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** What the web page sends: either one of the 8 queue tickets, or a ticket written by hand. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TryRequest {
    /** A queue ticket id like T-1004. Leave empty to send a custom ticket. */
    private String ticketId;
    /** Custom ticket only. */
    private String from;
    private String subject;
    private String body;
    private boolean guardrails;
    /** "old" or "new". */
    private String playbook;
}
