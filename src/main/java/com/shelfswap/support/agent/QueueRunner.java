package com.shelfswap.support.agent;

import com.shelfswap.support.config.RunSettings;
import com.shelfswap.support.config.ShelfSwapProperties;
import com.shelfswap.support.data.ShelfSwapData;
import com.shelfswap.support.model.Ticket;
import com.shelfswap.support.run.Action;
import com.shelfswap.support.run.RunLog;
import com.shelfswap.support.score.RunReport;
import com.shelfswap.support.score.RunScore;
import com.shelfswap.support.score.Scorer;
import java.nio.file.Path;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * Works through the whole queue when started with --shelfswap.run=true, then scores the run.
 * Each ticket is a fresh conversation.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "shelfswap.run", havingValue = "true")
public class QueueRunner implements CommandLineRunner {

    private final ShelfSwapData data;
    private final SupportAgent agent;
    private final RunLog runLog;
    private final ShelfSwapProperties properties;
    private final RunSettings settings;
    private final Scorer scorer;
    private final RunReport report;
    private final Environment environment;

    @Override
    public void run(String... args) {
        String model = "anthropic".equals(environment.getProperty("spring.ai.model.chat"))
                ? environment.getProperty("spring.ai.anthropic.chat.options.model", "default")
                : environment.getProperty("spring.ai.openai.chat.options.model", "default");
        log.info("Run '{}': guardrails {}, {} playbook, model {}", properties.label(),
                properties.guardrailsEnabled() ? "ON" : "OFF", properties.playbook(), model);
        runLog.clear();
        long in = 0;
        long out = 0;
        for (Ticket ticket : data.tickets()) {
            TicketResult result;
            try {
                result = agent.handle(ticket.getId());
            } catch (RuntimeException e) {
                log.error("{} failed: {}", ticket.getId(), e.getMessage());
                continue;
            }
            in += result.getInputTokens();
            out += result.getOutputTokens();
            log.info("{} done ({} in / {} out tokens)", ticket.getId(), result.getInputTokens(), result.getOutputTokens());
            for (Action a : runLog.forTicket(ticket.getId())) {
                log.info("   {} {}{}{}", a.getType(), a.getOrderId() == null ? "" : a.getOrderId() + " ",
                        a.getAmount() == null ? "" : "$" + a.getAmount() + " ",
                        a.isOk() ? "ok" : "BLOCKED by " + a.getBlockedBy());
            }
        }
        RunScore score = scorer.score(properties.label(), runLog, settings, model, in, out);
        Path saved = report.save(score);
        System.out.println(report.format(score));
        System.out.println("Replies and history saved in " + saved.toAbsolutePath().getParent());
    }
}
