package com.shelfswap.support.web;

import com.shelfswap.support.run.Action;
import java.math.BigDecimal;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** What the page shows after the agent handled one ticket. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TryResponse {
    private String ticketId;
    private boolean guardrails;
    private String playbook;
    private String model;
    /** Every tool action in order, including the ones a guardrail blocked. */
    private List<Action> actions;
    private String reply;
    /** For the 8 queue tickets: the scorer's verdict. Null for custom tickets. */
    private String verdict;
    private Boolean pass;
    private long inputTokens;
    private long outputTokens;
    private BigDecimal costUsd;
    private String error;
}
