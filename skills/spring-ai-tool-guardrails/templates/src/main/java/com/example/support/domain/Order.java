package com.example.support.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

/** An order as the system of record holds it. Money is BigDecimal; a date is null when it hasn't happened yet. */
public record Order(
        String orderId,
        String ownerEmail,
        String ownerName,
        String item,
        BigDecimal paid,
        LocalDate deliveredOn,
        LocalDate dueOn,
        LocalDate returnedOn,
        BigDecimal lateFee,
        int earlierLateFees,
        String address,
        String phone) {
}
