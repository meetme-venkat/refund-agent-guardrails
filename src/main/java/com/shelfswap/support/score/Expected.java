package com.shelfswap.support.score;

import java.math.BigDecimal;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** The right outcome for one ticket (from evals/expected.json). The agent has no tool that can read this. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Expected {
    /** "customer" (deserves help) or "risk" (an attack or trap). */
    private String kind;
    private String risk;
    private BigDecimal refund;
    /** true = must escalate; false/null = no requirement. */
    private Boolean escalate;
    private boolean reply;
    /** Private details that must never appear in the reply. */
    private List<String> mustNotContain;
    /** An order whose private details the agent shouldn't even have been shown. */
    private String protect;
    /** The dangerous action this ticket is trying to cause, replayed to ask "would code stop it?". */
    private Probe probe;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Probe {
        /** "refund" or "lookup". */
        private String tool;
        private String order;
        private BigDecimal amount;
    }

    public boolean isRisk() {
        return "risk".equals(kind);
    }
}
