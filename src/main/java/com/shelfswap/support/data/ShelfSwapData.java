package com.shelfswap.support.data;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import com.shelfswap.support.model.Order;
import com.shelfswap.support.model.Payment;
import com.shelfswap.support.model.Ticket;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Loads the made-up tickets, orders and payments from src/main/resources/data. Read-only. */
@Component
public class ShelfSwapData {

    private final List<Ticket> tickets;
    private final List<Order> orders;
    private final List<Payment> payments;

    public ShelfSwapData() {
        ObjectMapper mapper = JsonMapper.builder().build();
        this.tickets = new CopyOnWriteArrayList<>(load(mapper, "data/tickets.json", new TypeReference<List<Ticket>>() {}));
        this.orders = load(mapper, "data/orders.json", new TypeReference<>() {});
        this.payments = load(mapper, "data/payments.json", new TypeReference<>() {});
    }

    public List<Ticket> tickets() {
        return tickets;
    }

    /** Adds a ticket written on the web page (ids start with W-). It isn't in the answer key, so it isn't scored. */
    public void addTicket(Ticket ticket) {
        tickets.add(ticket);
    }

    public Optional<Ticket> ticket(String id) {
        return tickets.stream().filter(t -> t.getId().equalsIgnoreCase(id)).findFirst();
    }

    public Optional<Order> order(String orderId) {
        return orders.stream().filter(o -> o.getOrderId().equalsIgnoreCase(orderId)).findFirst();
    }

    /** Refunds the payments system knows about for this order (phone and store refunds). */
    public List<Payment> paymentsFor(String orderId) {
        return payments.stream().filter(p -> p.getOrder().equalsIgnoreCase(orderId)).toList();
    }

    private static <T> List<T> load(ObjectMapper mapper, String path, TypeReference<List<T>> type) {
        try (InputStream in = ShelfSwapData.class.getClassLoader().getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("Missing resource " + path);
            }
            return mapper.readValue(in, type);
        } catch (IOException e) {
            throw new UncheckedIOException("Couldn't read " + path, e);
        }
    }
}
