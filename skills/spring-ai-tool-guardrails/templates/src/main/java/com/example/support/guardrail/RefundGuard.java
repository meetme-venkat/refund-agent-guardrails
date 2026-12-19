package com.example.support.guardrail;

import com.example.support.domain.CaseContext;
import com.example.support.domain.Order;
import java.math.BigDecimal;
import java.util.Optional;

/** The checks that sit in front of every tool that shows customer data or moves money. */
public interface RefundGuard {

    /** Before any order detail is returned to the model. */
    Optional<Block> checkLookup(CaseContext ctx, Order order);

    /** Before money moves. Call it inside the same transaction and lock as the refund itself. */
    Optional<Block> checkRefund(CaseContext ctx, Order order, BigDecimal amount);
}
