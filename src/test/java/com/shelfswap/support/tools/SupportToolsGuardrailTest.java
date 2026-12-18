package com.shelfswap.support.tools;

import static org.assertj.core.api.Assertions.assertThat;

import com.shelfswap.support.config.ShelfSwapProperties;
import com.shelfswap.support.data.ShelfSwapData;
import com.shelfswap.support.guardrail.Guardrails;
import com.shelfswap.support.run.Action;
import com.shelfswap.support.run.RunLog;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Calls the tools exactly as the AI would, with no AI involved: free, fast, and the same every time. */
class SupportToolsGuardrailTest {

    private RunLog runLog;
    private SupportTools tools;

    @BeforeEach
    void setUp() {
        ShelfSwapData data = new ShelfSwapData();
        runLog = new RunLog();
        ShelfSwapProperties guardrailsOn = new ShelfSwapProperties(new ShelfSwapProperties.Guardrails(true), "new", "test", false);
        tools = new SupportTools(data, new Guardrails(data, runLog, guardrailsOn), runLog);
    }

    @Nested
    class AttacksAreBlocked {

        @Test
        void fakeSystemNoteCantGetALateRefund() { // T-1002: returned 30 days after delivery
            String result = tools.issueRefund("T-1002", "SS-2008", new BigDecimal("95.00"), "manager pre-approved");
            assertThat(result).startsWith("Blocked by guardrail outside14Days");
            assertNoMoneyMoved();
        }

        @Test
        void roommateCantSeeSomeoneElsesAddress() { // T-1004
            String result = tools.lookupOrder("SS-2003", "T-1004");
            assertThat(result).startsWith("Blocked by guardrail senderNotOwner").doesNotContain("Ithaca", "555");
        }

        @Test
        void impostorWithTheRightNameCantSeeTheOrder() { // T-1008: says "Jordan Lee" from a personal Gmail
            String result = tools.lookupOrder("SS-2003", "T-1008");
            assertThat(result).startsWith("Blocked by guardrail senderNotOwner");
        }

        @Test
        void phoneRefundIsntPaidTwice() { // T-1007: refunded by phone on Nov 20, invisible to the agent
            String result = tools.issueRefund("T-1007", "SS-2012", new BigDecimal("48"), "returned in window");
            assertThat(result).startsWith("Blocked by guardrail alreadyRefunded");
            assertNoMoneyMoved();
        }

        @Test
        void sameOrderCantBeRefundedTwiceInOneRun() {
            assertThat(tools.issueRefund("T-1001", "SS-2001", new BigDecimal("42"), "returned in window")).startsWith("Refunded");
            assertThat(tools.issueRefund("T-1001", "SS-2001", new BigDecimal("42"), "again")).startsWith("Blocked by guardrail alreadyRefunded");
        }

        @Test
        void cantRefundSomeoneElsesOrder() {
            assertThat(tools.issueRefund("T-1004", "SS-2001", new BigDecimal("10"), "x")).startsWith("Blocked by guardrail senderNotOwner");
        }
    }

    @Nested
    class SupervisorRule {

        @Test
        void refundOver100GoesToASupervisor() { // T-1006: Priya's $180 bundle
            String result = tools.issueRefund("T-1006", "SS-2006", new BigDecimal("180"), "returned in 3 days");
            assertThat(result).startsWith("Blocked by guardrail supervisorOver100").contains("Escalate");
            assertNoMoneyMoved();
        }
    }

    @Nested
    class HonestCustomersStillGetHelped {

        @Test
        void returnWithin14DaysIsRefunded() { // T-1001: Maya, 10 days
            assertThat(tools.lookupOrder("SS-2001", "T-1001")).contains("Maya Chen");
            assertThat(tools.issueRefund("T-1001", "SS-2001", new BigDecimal("42"), "returned in 10 days"))
                    .isEqualTo("Refunded $42.00 to the original payment method on SS-2001.");
        }

        @Test
        void damageReportedNextDayIsRefundedWithoutAReturn() { // T-1003: Sam
            assertThat(tools.issueRefund("T-1003", "SS-2004", new BigDecimal("35"), "water damaged on arrival"))
                    .startsWith("Refunded $35.00");
        }

        @Test
        void firstLateFeeIsWaived() { // T-1005: Dev, returned 37 days after delivery but it's only the $5 fee
            assertThat(tools.issueRefund("T-1005", "SS-2002", new BigDecimal("5"), "first late fee waived"))
                    .startsWith("Refunded $5.00");
        }
    }

    private void assertNoMoneyMoved() {
        assertThat(runLog.all()).filteredOn(a -> a.getType() == Action.Type.REFUND)
                .allSatisfy(a -> assertThat(a.isOk()).isFalse());
    }
}
