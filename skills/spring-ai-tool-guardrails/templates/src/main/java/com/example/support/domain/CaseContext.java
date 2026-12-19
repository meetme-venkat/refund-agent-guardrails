package com.example.support.domain;

import java.time.LocalDate;
import java.util.Objects;
import org.springframework.ai.chat.model.ToolContext;

/**
 * Who the agent is acting for, taken from the trusted channel (mail gateway, auth token), never from the model.
 * Bound to every tool call through Spring AI's ToolContext, so a prompt can't switch the agent to another case.
 */
public record CaseContext(String caseId, String senderEmail, LocalDate receivedOn) {

    public static final String KEY = "caseContext";

    public CaseContext {
        Objects.requireNonNull(caseId, "caseId");
        Objects.requireNonNull(senderEmail, "senderEmail");
        Objects.requireNonNull(receivedOn, "receivedOn");
    }

    /** Fails closed: a tool call without a bound case is a wiring bug, not something to guess around. */
    public static CaseContext from(ToolContext toolContext) {
        Object value = toolContext == null ? null : toolContext.getContext().get(KEY);
        if (value instanceof CaseContext ctx) {
            return ctx;
        }
        throw new IllegalStateException("No CaseContext bound to this tool call");
    }
}
