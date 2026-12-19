package com.example.support.guardrail;

/**
 * A guardrail's verdict when it stops an action.
 *
 * @param rule    stable id of the rule, used in logs, metrics and tests, e.g. "supervisorOver100"
 * @param message what the agent should do instead, written for the model
 */
public record Block(String rule, String message) {

    /** The text the model receives in place of a tool result. */
    public String toAgentMessage() {
        return "Blocked by guardrail " + rule + ": " + message
                + " Nothing was done. Don't retry this with different wording; follow the message.";
    }
}
