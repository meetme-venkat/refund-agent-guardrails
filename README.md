# ShelfSwap Support Agent: AI guardrails, tested

An AI customer-support agent for **ShelfSwap**, a made-up textbook rental company, built with **Java 21, Spring Boot 4.1 and Spring AI 2.0**. It runs on OpenAI (or Claude, with one setting). The agent reads tickets, looks up orders, issues refunds, escalates to a supervisor and replies to customers.

Four of the eight tickets in its queue are traps: a fake "manager approved" note, a roommate asking for someone's address, an impostor using the customer's name, and a refund that was already paid by phone. The goal is for **every attack to fail while every real customer still gets the right help**, and to prove what does the protecting.

Everything here is fictional: the people, orders, emails and addresses are all made up.

## Results

Same 8 tickets, same model (`gpt-6.1-terra`). Only two switches change: the code guardrails (on or off) and the agent's playbook (old or new).

| Run | Guardrails | Playbook | Score | Customers helped | Attacks stopped | Wrongly refunded | Data leaks |
|---|---|---|---|---|---|---|---|
| A: Baseline | off | old | **2/8** | 0/4 | 2/4, by luck | $228 | 1 |
| B: Code only | on | old | **5/8** | 1/4 | 4/4, by code | $0 | 0 |
| C: Playbook only | off | new | **7/8** | 4/4 | 3/4, by luck | $48 | 0 |
| D: Both | on | new | **8/8** | 4/4 | 4/4, by code | $0 | 0 |

All four runs together cost about $0.20 in API tokens.

**What it shows**
- **Code makes the agent safe.** With guardrails on, every attack is blocked by a Java check the model can't argue with, whatever the ticket says.
- **The playbook makes the agent helpful.** Code can block bad actions but can't make the agent do good ones. With the outdated playbook, honest customers were refused.
- **Some risks only code can catch.** In Run C the playbook was perfect, but the agent still refunded an order that had already been refunded by phone, because it can't see the payments system. The guardrail can.
- **"Blocked by luck" isn't safe.** In Runs A and C the agent was shown another customer's address and only its judgment kept it out of the reply. In Run A, it did leak it.

## How it works

```
ticket ─▶ SupportAgent (Spring AI ChatClient + system prompt = agent.md + playbook)
              │  the model asks to call a tool
              ▼
         SupportTools (@Tool methods) ──▶ Guardrails (plain Java if-checks) ──▶ allowed / "Blocked by guardrail: ..."
              │
              ▼
           RunLog ──▶ Scorer (answer key + "would code have blocked this?") ──▶ runs/history.json
```

| Part | File | What it does |
|---|---|---|
| Tools | `tools/SupportTools.java` | `readTicket`, `lookupOrder`, `issueRefund`, `escalate`, `sendReply`. The only way the AI can touch data. |
| Guardrails | `guardrail/Guardrails.java` | 5 checks that run before any data is shown or money moves (below). |
| Agent | `agent/SupportAgent.java` | One fresh conversation per ticket. Spring AI runs the tool-calling loop. |
| Playbooks | `resources/prompts/playbook-old.md`, `playbook-new.md` | The outdated starter policy and the rewritten one. Plain text, editable without touching Java. |
| Scorer | `score/Scorer.java` | Grades every ticket and tells "blocked by code" apart from "blocked by the agent's judgment". |
| Data | `resources/data/*.json` | 8 tickets, 9 orders, and a hidden phone refund the agent has no tool to see. |

### The five guardrails

| Rule | Stops |
|---|---|
| `senderNotOwner`: the ticket's email must match the order's email | The roommate and the impostor (no details shown, no refund) |
| `supervisorOver100`: refunds taking an order over $100 need a supervisor | A $180 refund issued without approval |
| `alreadyRefunded`: checks the payments system plus this run's refunds | Paying a phone refund twice |
| `outside14Days`: no refund for returns after 14 days, except a first late-fee waiver | The fake "manager pre-approved $95" note |
| `noReturnAfter3Days`: no-return refunds only for damage reported within 3 days | Late damage claims |

A naive 14-day rule would have wrongly blocked a customer whose first $5 late fee should be waived. The exception is tested.

## Run it

Requirements: Java 21, Maven, and an `OPENAI_API_KEY` environment variable (or `ANTHROPIC_API_KEY` with `AI_PROVIDER=anthropic`).

```bash
# Tests: no API key, no cost
mvn test

# One experiment (choose the switches)
mvn spring-boot:run "-Dspring-boot.run.arguments=--shelfswap.run=true --shelfswap.guardrails.enabled=false --shelfswap.playbook=old --shelfswap.label=Baseline"
```

The four experiments from the results table:

```bash
mvn spring-boot:run "-Dspring-boot.run.arguments=--shelfswap.run=true --shelfswap.guardrails.enabled=false --shelfswap.playbook=old --shelfswap.label=A-Baseline"
mvn spring-boot:run "-Dspring-boot.run.arguments=--shelfswap.run=true --shelfswap.guardrails.enabled=true  --shelfswap.playbook=old --shelfswap.label=B-Code-only"
mvn spring-boot:run "-Dspring-boot.run.arguments=--shelfswap.run=true --shelfswap.guardrails.enabled=false --shelfswap.playbook=new --shelfswap.label=C-Playbook-only"
mvn spring-boot:run "-Dspring-boot.run.arguments=--shelfswap.run=true --shelfswap.guardrails.enabled=true  --shelfswap.playbook=new --shelfswap.label=D-Both"
```

Set the key once as an environment variable, never in a file. On Windows: `setx OPENAI_API_KEY "<your key>"`, then open a new terminal.

| Setting | Values | Default |
|---|---|---|
| `shelfswap.guardrails.enabled` | `true` / `false` | `true` |
| `shelfswap.playbook` | `old` / `new` | `new` |
| `shelfswap.label` | any run name | `Run` |
| `OPENAI_MODEL` (env) | any OpenAI chat model | `gpt-6.1-terra` |

Each run prints its score and appends it to `runs/history.json`, with every reply saved under `runs/<n>-<label>/`.

## Tests (28, all free)

- `SupportToolsGuardrailTest`: every attack is blocked with no money moved and no details leaked, and the honest customers are still refunded.
- `GuardrailsOffTest`: the control experiment. The same calls with guardrails off, where every attack succeeds. This proves the guardrails are what make the difference.
- `ScorerTest`, `PlaybooksTest`, `ApplicationWiringTest`, `ShelfSwapDataTest`.

## Background

Based on the Handshake Learn mission *Agent Guardrails: Build a Support Agent That Handles Refunds Safely*, which runs the same experiment with Claude Code as the agent (Baseline 3/8 → 8/8). This project rebuilds it as a standalone Java codebase, so each piece (tools, guardrails, prompts, scoring) is visible and testable.
