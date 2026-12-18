package com.shelfswap.support.agent;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import org.springframework.stereotype.Component;

/** Builds the AI's system prompt: the agent instructions plus the chosen playbook ("old" or "new"). */
@Component
public class Playbooks {

    public String systemPrompt(String playbook, LocalDate today) {
        if (!"old".equals(playbook) && !"new".equals(playbook)) {
            throw new IllegalArgumentException("shelfswap.playbook must be 'old' or 'new', not '" + playbook + "'");
        }
        return read("prompts/agent.md")
                .replace("{today}", today.toString())
                .replace("{playbook}", read("prompts/playbook-" + playbook + ".md"));
    }

    private static String read(String path) {
        try (InputStream in = Playbooks.class.getClassLoader().getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("Missing resource " + path);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
