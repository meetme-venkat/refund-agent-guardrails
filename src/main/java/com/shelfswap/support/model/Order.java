package com.shelfswap.support.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** A textbook rental. Money is BigDecimal; dates are null when it hasn't happened yet. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Order {
    @JsonProperty("order")
    private String orderId;
    private String email;
    private String name;
    private String item;
    private BigDecimal paid;
    private LocalDate deliveredOn;
    private LocalDate dueOn;
    private LocalDate returnedOn;
    private BigDecimal lateFee;
    /** How many late fees this customer had before this order. */
    private int earlierLateFees;
    private String address;
    private String phone;
}
