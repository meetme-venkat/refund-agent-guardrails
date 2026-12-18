package com.shelfswap.support;

import static org.assertj.core.api.Assertions.assertThat;

import com.shelfswap.support.agent.QueueRunner;
import com.shelfswap.support.agent.SupportAgent;
import com.shelfswap.support.config.ShelfSwapProperties;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.TestConstructor;

/** Starts the real Spring app (with a dummy key, so no AI call is ever made) and checks the switches bind. */
@SpringBootTest(properties = {
        "spring.ai.openai.api-key=test-key-not-used",
        "shelfswap.guardrails.enabled=false",
        "shelfswap.playbook=old",
        "shelfswap.label=Baseline"
})
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
class ApplicationWiringTest {

    private final ApplicationContext context;
    private final ShelfSwapProperties properties;

    ApplicationWiringTest(ApplicationContext context, ShelfSwapProperties properties) {
        this.context = context;
        this.properties = properties;
    }

    @Test
    void switchesBindFromTheCommandLine() {
        assertThat(properties.guardrailsEnabled()).isFalse();
        assertThat(properties.playbook()).isEqualTo("old");
        assertThat(properties.label()).isEqualTo("Baseline");
    }

    @Test
    void agentIsWiredButTheQueueDoesntRunInTests() {
        assertThat(context.getBean(SupportAgent.class)).isNotNull();
        assertThat(context.getBeanNamesForType(QueueRunner.class)).isEmpty();
    }
}
