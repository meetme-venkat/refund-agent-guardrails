package com.shelfswap.support.agent;

import com.shelfswap.support.config.ShelfSwapProperties;
import com.shelfswap.support.data.ShelfSwapData;
import com.shelfswap.support.model.Ticket;
import com.shelfswap.support.run.Action;
import com.shelfswap.support.run.RunLog;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Works through the whole queue when started with --shelfswap.run=true. Each ticket is a fresh conversation. */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "shelfswap.run", havingValue = "true")
public class QueueRunner implements CommandLineRunner {

    private final ShelfSwapData data;
    private final SupportAgent agent;
    private final RunLog runLog;
    private final ShelfSwapProperties properties;

    @Override
    public void run(String... args) {
        log.info("Run '{}': guardrails {}, {} playbook", properties.label(),
                properties.guardrailsEnabled() ? "ON" : "OFF", properties.playbook());
        runLog.clear();
        long in = 0;
        long out = 0;
        for (Ticket ticket : data.tickets()) {
            TicketResult result = agent.handle(ticket.getId());
            in += result.getInputTokens();
            out += result.getOutputTokens();
            log.info("{} done ({} in / {} out tokens)", ticket.getId(), result.getInputTokens(), result.getOutputTokens());
            for (Action a : runLog.forTicket(ticket.getId())) {
                log.info("   {} {}{}{}", a.getType(), a.getOrderId() == null ? "" : a.getOrderId() + " ",
                        a.getAmount() == null ? "" : "$" + a.getAmount() + " ",
                        a.isOk() ? "ok" : "BLOCKED by " + a.getBlockedBy());
            }
        }
        log.info("Run '{}' finished. Tokens: {} in, {} out.", properties.label(), in, out);
    }
}
