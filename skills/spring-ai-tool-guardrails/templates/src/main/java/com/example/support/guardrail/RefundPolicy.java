package com.example.support.guardrail;

import java.math.BigDecimal;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Policy numbers live in config, reviewed like code. The model never sees or sets them. */
@ConfigurationProperties("agent.guardrails.refund")
public record RefundPolicy(
        @DefaultValue("100") BigDecimal supervisorLimit,
        @DefaultValue("14") int refundWindowDays,
        @DefaultValue("3") int damageReportDays) {

    public RefundPolicy {
        if (supervisorLimit == null || supervisorLimit.signum() <= 0) {
            throw new IllegalArgumentException("supervisorLimit must be positive");
        }
        if (refundWindowDays <= 0 || damageReportDays <= 0) {
            throw new IllegalArgumentException("day limits must be positive");
        }
    }
}
