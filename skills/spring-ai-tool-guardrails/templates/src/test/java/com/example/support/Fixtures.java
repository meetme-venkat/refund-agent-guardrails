package com.example.support;

import com.example.support.domain.CaseContext;
import com.example.support.domain.Order;
import com.example.support.domain.OrderRepository;
import com.example.support.domain.PaymentGateway;
import com.example.support.domain.RefundLedger;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Test doubles. In production the ledger and orders are database tables and the gateway is your PSP. */
final class Fixtures {

    static final LocalDate DELIVERED = LocalDate.of(2026, 11, 10);

    static CaseContext caseFrom(String email, LocalDate receivedOn) {
        return new CaseContext("C-" + email.hashCode(), email, receivedOn);
    }

    static Order order(String id, String owner, String paid, LocalDate delivered, LocalDate returned,
                       String lateFee, int earlierLateFees) {
        return new Order(id, owner, "Owner Name", "Book", new BigDecimal(paid), delivered, delivered.plusDays(35),
                returned, new BigDecimal(lateFee), earlierLateFees, "1 Test St", "(555) 555-0100");
    }

    static final class Orders implements OrderRepository {
        final Map<String, Order> byId = new HashMap<>();
        Orders with(Order o) { byId.put(o.orderId(), o); return this; }
        @Override public Optional<Order> find(String id) { return Optional.ofNullable(byId.get(id)); }
    }

    static final class Ledger implements RefundLedger {
        final Map<String, BigDecimal> outOfBand = new HashMap<>();
        final Map<String, RefundReceipt> byKey = new HashMap<>();
        boolean down;

        @Override public BigDecimal refundedTotal(String orderId) {
            if (down) throw new IllegalStateException("payments DB unreachable");
            BigDecimal ours = byKey.values().stream().filter(r -> r.orderId().equals(orderId))
                    .map(RefundReceipt::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
            return ours.add(outOfBand.getOrDefault(orderId, BigDecimal.ZERO));
        }
        @Override public void lockOrder(String orderId) { }
        @Override public Optional<RefundReceipt> findByIdempotencyKey(String key) { return Optional.ofNullable(byKey.get(key)); }
        @Override public RefundReceipt record(String key, String orderId, BigDecimal amount, String caseId, String reason) {
            RefundReceipt r = new RefundReceipt(key, orderId, amount, "R-" + byKey.size());
            byKey.put(key, r);
            return r;
        }
    }

    static final class Payments implements PaymentGateway {
        final List<String> calls = new ArrayList<>();
        @Override public String refund(String orderId, BigDecimal amount, String key) {
            calls.add(orderId + " " + amount);
            return "PSP-" + calls.size();
        }
    }

    private Fixtures() { }
}
