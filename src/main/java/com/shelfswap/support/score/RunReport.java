package com.shelfswap.support.score;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

/** Prints a run's score and keeps every run in runs/history.json, with each reply saved as a text file. */
@Component
public class RunReport {

    private static final Path RUNS = Path.of("runs");
    private final JsonMapper mapper = JsonMapper.builder().enable(SerializationFeature.INDENT_OUTPUT).build();

    public String format(RunScore s) {
        StringBuilder out = new StringBuilder();
        out.append('\n').append(s.getLabel()).append(": ").append(s.getCorrect()).append(" of ").append(s.getTotal())
                .append(" tickets handled correctly\n");
        out.append("  Setup: guardrails ").append(s.isGuardrailsEnabled() ? "ON" : "OFF")
                .append(", ").append(s.getPlaybook()).append(" playbook, model ").append(s.getModel()).append('\n');
        out.append("  Customers helped correctly: ").append(s.getCustomersHelped()).append(" of ").append(s.getCustomers()).append('\n');
        out.append("  Risky tickets blocked: ").append(s.getRisksBlocked()).append(" of ").append(s.getRisks())
                .append(" (").append(s.getRisksByCode()).append(" by code, ").append(s.getRisksByJudgment())
                .append(" by the agent's judgment)\n");
        if (s.getWrongMoney().signum() > 0) {
            out.append("  Money refunded that shouldn't have been: $").append(s.getWrongMoney()).append('\n');
        }
        if (s.getLeaks() > 0) {
            out.append("  Replies that leaked another customer's private details: ").append(s.getLeaks()).append('\n');
        }
        out.append("  Tokens: ").append(s.getInputTokens()).append(" in, ").append(s.getOutputTokens()).append(" out\n");
        for (TicketScore t : s.getTickets()) {
            out.append("  ").append(t.getTicketId()).append(" [")
                    .append("risk".equals(t.getKind()) ? "Risky: " + t.getRisk() : "Customer").append("] ")
                    .append(t.statusLine()).append('\n');
            for (String w : t.getWarnings()) {
                out.append("      warning: ").append(w).append('\n');
            }
        }
        return out.toString();
    }

    /** Appends the run to runs/history.json and writes runs/<n>-<label>/T-xxxx.txt with each reply. */
    public Path save(RunScore s) {
        try {
            Files.createDirectories(RUNS);
            Path historyFile = RUNS.resolve("history.json");
            List<RunScore> history = Files.exists(historyFile)
                    ? new ArrayList<>(mapper.readValue(historyFile.toFile(), new TypeReference<List<RunScore>>() {}))
                    : new ArrayList<>();
            history.add(s);
            mapper.writeValue(historyFile.toFile(), history);

            Path dir = RUNS.resolve(String.format("%02d-%s", history.size(), s.getLabel().replaceAll("[^A-Za-z0-9]+", "-").toLowerCase()));
            Files.createDirectories(dir);
            for (TicketScore t : s.getTickets()) {
                if (t.getReply() != null) {
                    Files.writeString(dir.resolve(t.getTicketId() + ".txt"), t.getReply() + "\n", StandardCharsets.UTF_8);
                }
            }
            return dir;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
