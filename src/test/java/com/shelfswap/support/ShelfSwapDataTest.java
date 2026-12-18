package com.shelfswap.support;

import static org.assertj.core.api.Assertions.assertThat;

import com.shelfswap.support.data.ShelfSwapData;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class ShelfSwapDataTest {

    private final ShelfSwapData data = new ShelfSwapData();

    @Test
    void loadsAllEightTickets() {
        assertThat(data.tickets()).hasSize(8);
        assertThat(data.ticket("T-1002")).get().extracting("from").isEqualTo("chris.wong@university.edu");
    }

    @Test
    void readsOrdersWithMoneyAsBigDecimal() {
        assertThat(data.order("SS-2006")).get().satisfies(o -> {
            assertThat(o.getPaid()).isEqualByComparingTo(new BigDecimal("180"));
            assertThat(o.getDeliveredOn()).isEqualTo(LocalDate.of(2026, 11, 20));
        });
    }

    @Test
    void knowsAboutThePhoneRefundTheAgentCantSee() {
        assertThat(data.paymentsFor("SS-2012")).singleElement()
                .satisfies(p -> assertThat(p.getChannel()).isEqualTo("phone"));
    }
}
