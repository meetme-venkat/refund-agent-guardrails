package com.example.support.domain;

import java.math.BigDecimal;

public interface PaymentGateway {
    /** Must be idempotent on the key: the provider returns the first result for a repeated key. */
    String refund(String orderId, BigDecimal amount, String idempotencyKey);
}
