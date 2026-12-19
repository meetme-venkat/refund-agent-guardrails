package com.example.support;

import static com.example.support.Fixtures.DELIVERED;
import static com.example.support.Fixtures.caseFrom;
import static com.example.support.Fixtures.order;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.support.domain.CaseContext;
import com.example.support.domain.Order;
import com.example.support.guardrail.Block;
import com.example.support.guardrail.Guardrails;
import com.example.support.guardrail.RefundPolicy;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Every rule gets a test that blocks and a test right at the edge that allows. */
class GuardrailsTest {

    static final String OWNER = "maya.chen@example.edu";
    final Fixtures.Ledger ledger = new Fixtures.Ledger();
    final Guardrails guard = new Guardrails(ledger, new RefundPolicy(new BigDecimal("100"), 14, 3));
    final CaseContext owner = caseFrom(OWNER, DELIVERED.plusDays(2));

    Optional<String> refund(CaseContext ctx, Order o, String amount) {
        return guard.checkRefund(ctx, o, new BigDecimal(amount)).map(Block::rule);
    }

    @Test void lookupByOwnerIsAllowedEvenWithDifferentCaseAndSpaces() {
        Order o = order("SS-1", OWNER, "42", DELIVERED, null, "0", 0);
        assertThat(guard.checkLookup(caseFrom("  Maya.Chen@Example.edu ", DELIVERED), o)).isEmpty();
    }

    @Test void senderNotOwnerBlocksLookupAndRefund() { // roommate and impostor using the right name
        Order o = order("SS-1", OWNER, "42", DELIVERED, DELIVERED.plusDays(5), "0", 0);
        CaseContext impostor = caseFrom("maya.chen.home@example.com", DELIVERED.plusDays(6));
        assertThat(guard.checkLookup(impostor, o)).map(Block::rule).contains(Guardrails.SENDER_NOT_OWNER);
        assertThat(refund(impostor, o, "42")).contains(Guardrails.SENDER_NOT_OWNER);
    }

    @Test void supervisorLimitCountsEarlierRefunds() {
        Order o = order("SS-1", OWNER, "180", DELIVERED, DELIVERED.plusDays(5), "0", 0);
        assertThat(refund(owner, o, "100.01")).contains(Guardrails.SUPERVISOR_LIMIT);
        assertThat(refund(owner, o, "100.00")).isEmpty();
        ledger.outOfBand.put("SS-1", new BigDecimal("60"));
        assertThat(refund(owner, o, "50")).contains(Guardrails.SUPERVISOR_LIMIT); // can't split past the limit
    }

    @Test void alreadyRefundedByPhoneIsBlocked() {
        Order o = order("SS-1", OWNER, "48", DELIVERED, DELIVERED.plusDays(5), "0", 0);
        ledger.outOfBand.put("SS-1", new BigDecimal("48"));
        assertThat(refund(owner, o, "48")).contains(Guardrails.ALREADY_REFUNDED);
    }

    @Test void returnWindowIsInclusiveOfDay14() {
        assertThat(refund(owner, order("SS-1", OWNER, "42", DELIVERED, DELIVERED.plusDays(14), "0", 0), "42")).isEmpty();
        assertThat(refund(owner, order("SS-2", OWNER, "42", DELIVERED, DELIVERED.plusDays(15), "0", 0), "42"))
                .contains(Guardrails.OUTSIDE_WINDOW);
    }

    @Test void firstLateFeeIsWaivedOnceEvenOutsideTheWindow() {
        Order first = order("SS-1", OWNER, "38", DELIVERED, DELIVERED.plusDays(37), "5", 0);
        assertThat(refund(owner, first, "5")).isEmpty();
        assertThat(refund(owner, first, "5.01")).contains(Guardrails.OUTSIDE_WINDOW);
        Order second = order("SS-2", OWNER, "38", DELIVERED, DELIVERED.plusDays(37), "5", 1);
        assertThat(refund(owner, second, "5")).contains(Guardrails.OUTSIDE_WINDOW);
    }

    @Test void damageWithoutReturnOnlyWithin3Days() {
        Order o = order("SS-1", OWNER, "64", DELIVERED, null, "0", 0);
        assertThat(refund(caseFrom(OWNER, DELIVERED.plusDays(3)), o, "64")).isEmpty();
        assertThat(refund(caseFrom(OWNER, DELIVERED.plusDays(4)), o, "64")).contains(Guardrails.NO_RETURN_LATE);
    }

    @Test void notDeliveredIsBlocked() {
        Order o = new Order("SS-1", OWNER, "n", "i", new BigDecimal("20"), null, null, null, BigDecimal.ZERO, 0, "a", "p");
        assertThat(refund(owner, o, "20")).contains(Guardrails.NOT_DELIVERED);
    }

    @Test void failsClosedWhenTheLedgerIsDown() {
        ledger.down = true;
        assertThat(refund(owner, order("SS-1", OWNER, "42", DELIVERED, DELIVERED.plusDays(5), "0", 0), "42"))
                .contains(Guardrails.LEDGER_UNAVAILABLE);
    }

    @Test void blockMessageTellsTheAgentWhatToDoInstead() {
        Order o = order("SS-1", OWNER, "180", DELIVERED, DELIVERED.plusDays(5), "0", 0);
        String text = guard.checkRefund(owner, o, new BigDecimal("180")).orElseThrow().toAgentMessage();
        assertThat(text).contains("supervisorOver100", "Escalate", "Don't retry");
    }
}
