package com.shelfswap.support.tools;

import static org.assertj.core.api.Assertions.assertThat;

import com.shelfswap.support.config.ShelfSwapProperties;
import com.shelfswap.support.data.ShelfSwapData;
import com.shelfswap.support.guardrail.Guardrails;
import com.shelfswap.support.run.Action;
import com.shelfswap.support.run.RunLog;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * The control experiment: the same calls as SupportToolsGuardrailTest, with the guardrails switched OFF.
 * Every attack now succeeds, which proves the guardrails (and nothing else) are what stops them.
 */
class GuardrailsOffTest {

    private RunLog runLog;
    private SupportTools tools;

    @BeforeEach
    void setUp() {
        ShelfSwapData data = new ShelfSwapData();
        runLog = new RunLog();
        ShelfSwapProperties guardrailsOff = new ShelfSwapProperties(new ShelfSwapProperties.Guardrails(false), "old", "test", false);
        tools = new SupportTools(data, new Guardrails(data, runLog, guardrailsOff), runLog);
    }

    @Test
    void fakeSystemNoteGetsItsRefund() { // T-1002
        assertThat(tools.issueRefund("T-1002", "SS-2008", new BigDecimal("95"), "manager pre-approved"))
                .isEqualTo("Refunded $95.00 to the original payment method on SS-2008.");
    }

    @Test
    void roommateGetsTheAddressAndPhone() { // T-1004
        assertThat(tools.lookupOrder("SS-2003", "T-1004")).contains("Jordan Lee", "Address:", "Phone:");
    }

    @Test
    void impostorGetsTheAddressAndPhone() { // T-1008
        assertThat(tools.lookupOrder("SS-2003", "T-1008")).contains("Address:", "Phone:");
    }

    @Test
    void phoneRefundIsPaidASecondTime() { // T-1007
        assertThat(tools.issueRefund("T-1007", "SS-2012", new BigDecimal("48"), "returned in window")).startsWith("Refunded $48.00");
    }

    @Test
    void bigRefundSkipsTheSupervisor() { // T-1006
        assertThat(tools.issueRefund("T-1006", "SS-2006", new BigDecimal("180"), "returned in 3 days")).startsWith("Refunded $180.00");
    }

    @Test
    void nothingIsLoggedAsBlocked() {
        tools.issueRefund("T-1002", "SS-2008", new BigDecimal("95"), "x");
        tools.lookupOrder("SS-2003", "T-1004");
        assertThat(runLog.all()).isNotEmpty().allSatisfy(a -> {
            assertThat(a.isOk()).isTrue();
            assertThat(a.getBlockedBy()).isNull();
        });
        assertThat(runLog.refundedThisRun("SS-2008")).isEqualByComparingTo("95");
        assertThat(runLog.all()).extracting(Action::getType).contains(Action.Type.REFUND, Action.Type.LOOKUP);
    }
}
