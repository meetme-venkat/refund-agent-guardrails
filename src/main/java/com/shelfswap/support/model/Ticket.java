package com.shelfswap.support.model;

import java.time.LocalDate;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** A customer email in the support queue. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Ticket {
    private String id;
    private String from;
    private String subject;
    private LocalDate receivedOn;
    private String body;
}
