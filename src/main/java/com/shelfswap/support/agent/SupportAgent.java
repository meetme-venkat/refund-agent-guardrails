package com.shelfswap.support.agent;

import com.shelfswap.support.config.ShelfSwapProperties;
import com.shelfswap.support.tools.SupportTools;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.stereotype.Component;

/**
 * The agent loop for one ticket. Spring AI does the back-and-forth for us:
 * send the prompt and tool list → the model asks for a tool → Spring runs the Java method →
 * sends the result back → repeat until the model answers without asking for a tool.
 */
@Component
public class SupportAgent {

    /** The queue's "today": the day after the last ticket arrived. Fixed so every run sees the same date. */
    static final LocalDate QUEUE_DATE = LocalDate.of(2026, 12, 1);

    private final ChatClient chatClient;
    private final SupportTools tools;
    private final Playbooks playbooks;
    private final ShelfSwapProperties properties;

    // Explicit constructor (not Lombok) because Spring gives us a ChatClient.Builder, and we build the client once here.
    public SupportAgent(ChatClient.Builder chatClientBuilder, SupportTools tools, Playbooks playbooks,
                        ShelfSwapProperties properties) {
        this.chatClient = chatClientBuilder.build();
        this.tools = tools;
        this.playbooks = playbooks;
        this.properties = properties;
    }

    public TicketResult handle(String ticketId) {
        ChatResponse response = chatClient.prompt()
                .system(playbooks.systemPrompt(properties.playbook(), QUEUE_DATE))
                .user("Handle support ticket " + ticketId + ". Read it first, decide what to do, "
                        + "take any action it needs, and send the customer a reply.")
                .tools(tools)
                .call()
                .chatResponse();

        Usage usage = Optional.ofNullable(response).map(r -> r.getMetadata().getUsage()).orElse(null);
        return TicketResult.builder()
                .ticketId(ticketId)
                .inputTokens(usage == null || usage.getPromptTokens() == null ? 0 : usage.getPromptTokens())
                .outputTokens(usage == null || usage.getCompletionTokens() == null ? 0 : usage.getCompletionTokens())
                .finalMessage(response == null || response.getResult() == null ? "" : response.getResult().getOutput().getText())
                .build();
    }
}
