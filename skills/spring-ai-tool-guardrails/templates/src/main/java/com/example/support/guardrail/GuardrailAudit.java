package com.example.support.guardrail;

import java.math.BigDecimal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** One structured line per guarded action, allowed or blocked. Ship it to your log store and alert on spikes. */
@Component
public class GuardrailAudit {

    private static final Logger log = LoggerFactory.getLogger("guardrail.audit");

    public void allowed(String action, String caseId, String orderId, BigDecimal amount) {
        log.info("guardrail action={} outcome=allowed case={} order={} amount={}", action, caseId, orderId, amount);
    }

    public void blocked(String action, String caseId, String orderId, BigDecimal amount, Block block) {
        log.warn("guardrail action={} outcome=blocked rule={} case={} order={} amount={}",
                action, block.rule(), caseId, orderId, amount);
    }
}
