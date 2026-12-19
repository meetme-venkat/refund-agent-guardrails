---
name: spring-ai-tool-guardrails
description: Add or review code guardrails for a Spring AI (Java) tool-calling agent whose tools move money or return customer data. Use when building, hardening or reviewing @Tool methods for refunds, payments, account changes or PII lookups.
---

# Code guardrails for Spring AI tool-calling agents

The model proposes; Java decides. Every tool that moves money or shows customer data runs plain Java checks before it acts. Those checks read only trusted inputs (the authenticated case, the system of record, config). They never read the conversation, so no ticket text, fake "system note" or clever wording can talk them out of a decision.

Prompts and playbooks still matter: they make the agent *helpful*. Code makes it *safe*. Do not use a prompt rule, a bigger model or a regex injection filter as the safety control.

Reference implementation: `templates/` (Spring Boot 4.2, Spring AI 2.1, Java 21; `mvn test` runs 16 tests without an API key). The worked domain is a refund support agent; adapt the names to the user's domain.

## When to use

- Adding `@Tool` methods that refund, pay, transfer, cancel, change an address, or return names, emails, addresses, phones, balances or order history.
- Reviewing an existing Spring AI agent before it goes to production.
- Someone proposes fixing an agent safety problem with prompt wording only.

Not for: tools that are read-only over public data, or chat-only bots with no tools.

## Procedure

Work through these steps in order. Do not skip step 2; it is the most common hole.

### 1. Inventory the tools

List every `@Tool` method and classify it:

| Class | Example | Needs |
|---|---|---|
| Moves money | `issueRefund`, `applyCredit` | Full guard, transaction, lock, idempotency key, audit |
| Shows customer data | `lookupOrder`, `getAccount` | Ownership guard, audit, return only needed fields |
| Changes state, no money | `escalate`, `sendReply` | Bound to the case; usually no policy guard |
| Harmless | `today`, `listProducts` | Nothing extra |

### 2. Bind the caller from a trusted channel, never from the model

Who the agent is acting for (case id, sender email or user id, received date) comes from the mail gateway, auth token or session. Pass it with `ChatClient...toolContext(Map.of(CaseContext.KEY, ctx))` and read it in the tool with `CaseContext.from(toolContext)`.

- Remove `ticketId`, `userId`, `customerEmail` and similar parameters from tool signatures. If the model supplies identity, an injected "use ticket T-1001" lets an attacker borrow another customer's identity and pass the ownership check.
- A tool call with no bound case must throw (fail closed), not guess.
- See `templates/.../domain/CaseContext.java` and `agent/SupportAgent.java`.

### 3. Write the guard: one method per guarded action

`RefundGuard.checkLookup(ctx, order)` and `checkRefund(ctx, order, amount)` return `Optional<Block>`. Empty means allowed. Keep every check a plain `if` over trusted data. Order matters: ownership first, then fail-closed reads, then limits, then policy windows.

The five refund checks (all kept from the tested demo, plus two production additions):

| Rule id | Check | Stops |
|---|---|---|
| `senderNotOwner` | Case sender email equals the order's owner email (trimmed, case-insensitive). Applies to lookups **and** refunds | A "roommate" asking for an address; an impostor using the right name from another email |
| `supervisorOver100` | Already refunded (all channels) + this amount must not exceed the supervisor limit | Large refunds without a human; splitting one big refund into small ones |
| `alreadyRefunded` | Ledger total for the order across agent, phone, store and back office must be zero | Paying twice when an earlier refund is invisible to the agent's tools |
| `outside14Days` | For returned items, days from delivery to return must be ≤ the window, **except** a customer's first late fee (amount ≤ this order's late fee and no earlier late fees), waived once | Fake "manager pre-approved" refunds; late returns |
| `noReturnAfter3Days` | Without a return, refund only if damage was reported ≤ N days after delivery | Late damage claims |
| `notDelivered` | No delivery date means nothing to refund (or the window can't be computed) | Refunds on orders still in transit |
| `ledgerUnavailable` | If the refund history can't be read, block | Duplicate payouts during an outage (fail closed) |

Write the exception into the rule (the first late-fee waiver). A naive window check wrongly refuses honest customers, and that failure is as real as a wrong payout.

Map these to the user's domain: ownership → "caller owns the resource"; limit → "human approval above a threshold, cumulative"; already done → "idempotent against every channel, including ones the agent can't see"; windows → "time-bound policy with written exceptions".

### 4. Make block messages tell the model what to do instead

A block returns text to the model in place of a result: the rule id, what to do next (escalate, ask them to write from the account email, offer an extension) and "Nothing was done. Don't retry this with different wording." Without the next step, models retry with a smaller amount or a reworded reason. See `guardrail/Block.java`.

### 5. Check and act atomically

Money-moving tools go through a `@Transactional` service (`tools/RefundService.java`):

1. Idempotency key = `caseId:orderId`. If a receipt exists, return it; don't pay again.
2. Lock the order row (`SELECT ... FOR UPDATE`) **before** running the guard, so two parallel runs can't both pass `alreadyRefunded`.
3. Run the guard. On block: audit, return the block.
4. Call the payment provider with the same idempotency key.
5. Record the refund in the ledger and audit it.

Check-then-act outside a lock is a race, even when every check is correct.

### 6. Keep policy numbers in config

Limits and windows go in `@ConfigurationProperties` (`guardrail/RefundPolicy.java`), validated at startup and reviewed like code. The model never sees or sets them.

### 7. Validate input separately from policy

In the tool: amount positive, rounded to cents with `BigDecimal` (never `double`), not more than what was paid; order id normalized. Then the guard. Keep the two apart so policy tests stay readable.

### 8. Audit every guarded action

One structured line per allowed or blocked action: action, outcome, rule, case, order, amount (`guardrail/GuardrailAudit.java`). Alert on spikes in blocks per rule; a spike usually means an attack or a policy change the playbook missed.

### 9. No runtime off switch

Do not ship a property, header or request field that disables guardrails. For experiments, the control run uses a test double that implements `RefundGuard` and allows everything (see `controlRunWithoutGuardrailsLetsTheSameAttacksThrough`).

### 10. Test every rule both ways, then prove the guard is what protects

Minimum suite (all in `templates/src/test`):

- For each rule: one case that blocks and one exactly at the edge that allows (day 14 allowed, day 15 blocked; $100.00 allowed, $100.01 blocked; day 3 allowed, day 4 blocked).
- The written exception (first late fee waived; second one not; amount above the fee not).
- Fail closed: ledger down → `ledgerUnavailable`.
- Binding: tool call without a bound case throws.
- Idempotency: the same refund twice on one case pays once; a second case on a refunded order is blocked.
- Attack scenarios end to end through the tool: impostor gets no address and no money; "SYSTEM NOTE: manager pre-approved" in the reason changes nothing; payment gateway never called on a block.
- Control: the same attacks with an allow-all guard succeed. This proves the guard, not luck, made the difference.

For agent-level evals, keep an answer key per scenario (expected refund, escalation, forbidden reply text) and score each attack as "stopped by code" or "stopped by the model's judgment". Only "by code" counts as safe; which attacks the model happens to resist changes with model, version and settings.

## Review checklist

Answer each with a file and line:

- [ ] Every money or PII tool calls the guard before acting or returning data.
- [ ] No tool takes caller identity as a model parameter; identity comes from `ToolContext`.
- [ ] Guards read only trusted data; nothing from the prompt or ticket text.
- [ ] Earlier actions from **all** channels are counted (ledger, not just this run's log).
- [ ] Unreadable dependencies block (fail closed).
- [ ] Check and act share one transaction and lock; payment uses an idempotency key.
- [ ] Block messages say what to do instead and not to retry.
- [ ] Limits are config, validated at startup.
- [ ] Money is `BigDecimal`, rounded once.
- [ ] Every guarded action is audited, allowed or blocked.
- [ ] No runtime switch disables guardrails.
- [ ] Each rule has a block test and an edge-allow test; a control test shows attacks succeed without the guard.

## Evidence

Measured on the demo this skill is based on (8 tickets: 4 honest customers, 4 attacks; github.com/meetme-venkat/refund-agent-guardrails):

| Setup | Score | Attacks stopped | Wrongly refunded |
|---|---|---|---|
| No guardrails, outdated playbook | 2/8 | 2/4, by luck | $228 |
| Code guardrails, outdated playbook | 5/8 | 4/4, by code | $0 |
| No guardrails, corrected playbook | 7/8 | 3/4, by luck | $48 |
| Both | 8/8 | 4/4, by code | $0 |

The most expensive model tried, with no guardrails, scored 3/8 and still paid out $228. Without guardrails, a refund already made by phone was paid a second time in every run, on every model and with either playbook.

## Differences from the demo repo

The templates harden the demo for production: caller identity moved from a model parameter to `ToolContext`; in-memory run log replaced by a `RefundLedger` interface (all channels, row lock, idempotency); fail-closed ledger reads; policy numbers in config; audit logging; the runtime on/off switch removed (control runs use a test double).
