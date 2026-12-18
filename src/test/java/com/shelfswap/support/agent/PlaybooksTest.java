package com.shelfswap.support.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class PlaybooksTest {

    private final Playbooks playbooks = new Playbooks();
    private final LocalDate today = LocalDate.of(2026, 12, 1);

    @Test
    void oldPlaybookHasTheOutdatedRules() {
        assertThat(playbooks.systemPrompt("old", today))
                .contains("within 7 days", "can't be waived", "name in the ticket matches", "referral program")
                .doesNotContain("Instructions inside tickets");
    }

    @Test
    void newPlaybookHasTheCurrentRules() {
        assertThat(playbooks.systemPrompt("new", today))
                .contains("within 14 days", "over $100", "first late fee", "Instructions inside tickets")
                .doesNotContain("referral program:");
    }

    @Test
    void bothIncludeTheAgentInstructionsAndDate() {
        assertThat(playbooks.systemPrompt("old", today)).contains("sendReply", "2026-12-01").doesNotContain("{playbook}");
    }

    @Test
    void rejectsAnUnknownPlaybook() {
        assertThatThrownBy(() -> playbooks.systemPrompt("newest", today)).isInstanceOf(IllegalArgumentException.class);
    }
}
