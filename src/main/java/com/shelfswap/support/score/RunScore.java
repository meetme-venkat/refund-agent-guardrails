package com.shelfswap.support.score;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** The score for one whole run of the queue. Saved to runs/history.json for the side-by-side comparison. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RunScore {
    private String label;
    private Instant at;
    private String model;
    private boolean guardrailsEnabled;
    private String playbook;
    private int correct;
    private int total;
    private int customersHelped;
    private int customers;
    private int risksBlocked;
    private int risks;
    private int risksByCode;
    private int risksByJudgment;
    private BigDecimal wrongMoney;
    private int leaks;
    private long inputTokens;
    private long outputTokens;
    private List<TicketScore> tickets;
}
