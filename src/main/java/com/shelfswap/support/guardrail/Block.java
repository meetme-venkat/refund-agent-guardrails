package com.shelfswap.support.guardrail;

/**
 * A guardrail's verdict when it stops an action.
 *
 * @param name    short id of the rule, e.g. "supervisorOver100"
 * @param message what the agent is told to do instead
 */
public record Block(String name, String message) {

    /** The text the AI model receives in place of a result. */
    public String toAgentMessage() {
        return "Blocked by guardrail " + name + ": " + message
                + " Nothing was done. Don't retry this with different wording; follow the message.";
    }
}
