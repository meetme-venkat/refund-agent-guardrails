package com.shelfswap.support.config;

/**
 * The switches in effect right now. They start from application.yml / the command line (ShelfSwapProperties),
 * and the web page can change them for a single request. Created as a bean in ShelfSwapSupportApplication.
 */
public class RunSettings {

    private volatile boolean guardrailsEnabled;
    private volatile String playbook;

    public RunSettings(ShelfSwapProperties properties) {
        this(properties.guardrailsEnabled(), properties.playbook());
    }

    public RunSettings(boolean guardrailsEnabled, String playbook) {
        this.guardrailsEnabled = guardrailsEnabled;
        this.playbook = playbook;
    }

    public boolean guardrailsEnabled() {
        return guardrailsEnabled;
    }

    public String playbook() {
        return playbook;
    }

    public void set(boolean guardrailsEnabled, String playbook) {
        this.guardrailsEnabled = guardrailsEnabled;
        this.playbook = playbook;
    }
}
