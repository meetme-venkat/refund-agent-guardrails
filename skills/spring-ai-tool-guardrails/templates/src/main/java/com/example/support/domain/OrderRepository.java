package com.example.support.domain;

import java.util.Optional;

public interface OrderRepository {
    Optional<Order> find(String orderId);
}
