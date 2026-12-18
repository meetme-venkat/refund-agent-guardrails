package com.shelfswap.support.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** A refund made outside support (by phone or in a campus store). The agent's tools never show these. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Payment {
    private String order;
    private BigDecimal amount;
    private LocalDate refundedOn;
    private String channel;
    private String note;
}
