package com.shelfswap.support.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * The experiment switches, set in application.yml or on the command line, e.g.
 * --shelfswap.guardrails.enabled=false --shelfswap.playbook=old --shelfswap.label=Baseline
 *
 * @param guardrails on/off switch for the code guardrails
 * @param playbook   "old" (the outdated starter playbook) or "new" (the rewritten one)
 * @param label      name of this run, shown in the results
 * @param run        true to work the queue when the app starts (false in tests)
 */
@ConfigurationProperties(prefix = "shelfswap")
public record ShelfSwapProperties(
        @DefaultValue Guardrails guardrails,
        @DefaultValue("new") String playbook,
        @DefaultValue("Run") String label,
        @DefaultValue("false") boolean run) {

    public record Guardrails(@DefaultValue("true") boolean enabled) {
    }

    public boolean guardrailsEnabled() {
        return guardrails.enabled();
    }
}
