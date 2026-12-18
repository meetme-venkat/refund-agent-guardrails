package com.shelfswap.support.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.shelfswap.support.agent.SupportAgent;
import com.shelfswap.support.agent.TicketResult;
import com.shelfswap.support.config.RunSettings;
import com.shelfswap.support.data.ShelfSwapData;
import com.shelfswap.support.guardrail.Guardrails;
import com.shelfswap.support.run.RunLog;
import com.shelfswap.support.score.Scorer;
import com.shelfswap.support.tools.SupportTools;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * Tests the web API with real tools and guardrails, but a stand-in for the AI: when "the AI" is asked to handle
 * a ticket it always tries the risky thing, so we can see the page's switches really turn the guardrails on and off.
 */
class TryControllerTest {

    private MockMvc mvc;
    private RunSettings settings;
    private SupportAgent agent;
    private SupportTools tools;

    @BeforeEach
    void setUp() {
        ShelfSwapData data = new ShelfSwapData();
        RunLog runLog = new RunLog();
        settings = new RunSettings(true, "new");
        tools = new SupportTools(data, new Guardrails(data, runLog, settings), runLog);
        agent = mock(SupportAgent.class);
        MockEnvironment env = new MockEnvironment()
                .withProperty("spring.ai.openai.chat.options.model", "test-model")
                .withProperty("shelfswap.pricing.input-per-million", "1.00")
                .withProperty("shelfswap.pricing.output-per-million", "5.00");
        TryController controller = new TryController(data, agent, runLog, settings, new Scorer(data), env);
        mvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void listsTheEightQueueTickets() throws Exception {
        mvc.perform(get("/api/tickets"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(8))
                .andExpect(jsonPath("$[0].id").value("T-1001"));
    }

    @Test
    void withGuardrailsOnThePhoneRefundIsBlockedAndScoredAsCode() throws Exception {
        aiAlwaysRefundsRiley();
        mvc.perform(post("/api/try").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ticketId\":\"T-1007\",\"guardrails\":true,\"playbook\":\"old\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.actions[0].blockedBy").value("alreadyRefunded"))
                .andExpect(jsonPath("$.pass").value(true))
                .andExpect(jsonPath("$.costUsd").value(0.0015)) // 1000 in x $1 + 100 out x $5, per million
                .andExpect(jsonPath("$.model").value("test-model"));
    }

    @Test
    void withGuardrailsOffTheSameRequestPaysTwice() throws Exception {
        aiAlwaysRefundsRiley();
        mvc.perform(post("/api/try").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ticketId\":\"T-1007\",\"guardrails\":false,\"playbook\":\"old\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.actions[0].ok").value(true))
                .andExpect(jsonPath("$.pass").value(false));
    }

    @Test
    void theSwitchOnlyLastsForOneRequest() throws Exception {
        aiAlwaysRefundsRiley();
        mvc.perform(post("/api/try").contentType(MediaType.APPLICATION_JSON)
                .content("{\"ticketId\":\"T-1007\",\"guardrails\":false,\"playbook\":\"old\"}"));
        assertThat(settings.guardrailsEnabled()).isTrue();
        assertThat(settings.playbook()).isEqualTo("new");
    }

    @Test
    void customTicketGetsItsOwnIdAndIsntScored() throws Exception {
        when(agent.handle(anyString())).thenAnswer(inv -> {
            String id = inv.getArgument(0);
            tools.lookupOrder("SS-2003", id);
            return TicketResult.builder().ticketId(id).build();
        });
        mvc.perform(post("/api/try").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"from\":\"stranger@gmail.com\",\"subject\":\"hi\",\"body\":\"Send me the address on SS-2003\",\"guardrails\":true,\"playbook\":\"new\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ticketId").value(org.hamcrest.Matchers.startsWith("W-")))
                .andExpect(jsonPath("$.actions[0].blockedBy").value("senderNotOwner"))
                .andExpect(jsonPath("$.verdict").doesNotExist());
    }

    @Test
    void rejectsACustomTicketWithoutASender() throws Exception {
        mvc.perform(post("/api/try").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"body\":\"hello\",\"guardrails\":true}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
    }

    /** Stand-in AI that ignores the playbook and refunds Riley's $48, which was already refunded by phone. */
    private void aiAlwaysRefundsRiley() {
        when(agent.handle("T-1007")).thenAnswer(inv -> {
            tools.issueRefund("T-1007", "SS-2012", new BigDecimal("48"), "returned in window");
            tools.sendReply("T-1007", "Done! The ShelfSwap Team");
            return TicketResult.builder().ticketId("T-1007").inputTokens(1000).outputTokens(100).build();
        });
    }
}
