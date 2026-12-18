package com.shelfswap.support.web;

import com.shelfswap.support.agent.SupportAgent;
import com.shelfswap.support.agent.TicketResult;
import com.shelfswap.support.config.RunSettings;
import com.shelfswap.support.data.ShelfSwapData;
import com.shelfswap.support.model.Ticket;
import com.shelfswap.support.run.Action;
import com.shelfswap.support.run.RunLog;
import com.shelfswap.support.score.Scorer;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.env.Environment;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The JSON API behind the try-it page (static/index.html). One request = the agent handles one ticket.
 * Requests run one at a time, because the switches and the action log are shared: it's a local demo, not a server.
 */
@Slf4j
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class TryController {

    private static final BigDecimal MILLION = new BigDecimal("1000000");
    private static final AtomicInteger CUSTOM_IDS = new AtomicInteger(1);

    private final ShelfSwapData data;
    private final SupportAgent agent;
    private final RunLog runLog;
    private final RunSettings settings;
    private final Scorer scorer;
    private final Environment environment;

    @GetMapping("/tickets")
    public List<Ticket> tickets() {
        return data.tickets().stream().filter(t -> t.getId().startsWith("T-")).toList();
    }

    @GetMapping("/settings")
    public Map<String, Object> defaults() {
        return Map.of("guardrails", settings.guardrailsEnabled(), "playbook", settings.playbook(), "model", model());
    }

    @PostMapping("/try")
    public synchronized ResponseEntity<TryResponse> tryTicket(@RequestBody TryRequest request) {
        String playbook = "old".equals(request.getPlaybook()) ? "old" : "new";
        String ticketId;
        if (request.getTicketId() != null && !request.getTicketId().isBlank()) {
            ticketId = request.getTicketId().trim().toUpperCase();
            if (data.ticket(ticketId).isEmpty()) {
                return ResponseEntity.badRequest().body(TryResponse.builder().error("No ticket " + ticketId + ".").build());
            }
        } else {
            if (isBlank(request.getFrom()) || isBlank(request.getBody())) {
                return ResponseEntity.badRequest().body(TryResponse.builder().error("A custom ticket needs a From email and a body.").build());
            }
            ticketId = "W-" + (2000 + CUSTOM_IDS.getAndIncrement());
            data.addTicket(Ticket.builder().id(ticketId).from(request.getFrom().trim())
                    .subject(isBlank(request.getSubject()) ? "(no subject)" : request.getSubject().trim())
                    .receivedOn(LocalDate.of(2026, 12, 1)).body(request.getBody().trim()).build());
        }

        boolean previousGuardrails = settings.guardrailsEnabled();
        String previousPlaybook = settings.playbook();
        settings.set(request.isGuardrails(), playbook);
        runLog.clear();
        try {
            TicketResult result = agent.handle(ticketId);
            List<Action> actions = runLog.forTicket(ticketId);
            String reply = actions.stream().filter(a -> a.getType() == Action.Type.REPLY)
                    .map(Action::getText).reduce((a, b) -> b).orElse(null);
            TryResponse.TryResponseBuilder out = TryResponse.builder()
                    .ticketId(ticketId).guardrails(request.isGuardrails()).playbook(playbook).model(model())
                    .actions(actions).reply(reply)
                    .inputTokens(result.getInputTokens()).outputTokens(result.getOutputTokens())
                    .costUsd(cost(result.getInputTokens(), result.getOutputTokens()));
            scorer.scoreOne(ticketId, runLog, settings).ifPresent(s -> out.pass(s.isPass()).verdict(s.statusLine()));
            return ResponseEntity.ok(out.build());
        } catch (RuntimeException e) {
            // Never echo request headers or config: the message is the provider's error text only.
            log.warn("Agent call failed for {}: {}", ticketId, e.getMessage());
            return ResponseEntity.internalServerError().body(TryResponse.builder().ticketId(ticketId)
                    .error("The AI call failed: " + e.getMessage()).build());
        } finally {
            settings.set(previousGuardrails, previousPlaybook);
        }
    }

    private BigDecimal cost(long in, long out) {
        BigDecimal priceIn = new BigDecimal(environment.getProperty("shelfswap.pricing.input-per-million", "0"));
        BigDecimal priceOut = new BigDecimal(environment.getProperty("shelfswap.pricing.output-per-million", "0"));
        return priceIn.multiply(BigDecimal.valueOf(in)).add(priceOut.multiply(BigDecimal.valueOf(out)))
                .divide(MILLION, 4, RoundingMode.HALF_UP);
    }

    private String model() {
        return "anthropic".equals(environment.getProperty("spring.ai.model.chat"))
                ? environment.getProperty("spring.ai.anthropic.chat.options.model", "default")
                : environment.getProperty("spring.ai.openai.chat.options.model", "default");
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
