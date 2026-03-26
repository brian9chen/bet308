# Sprint milestones and ownership

## How we manage scope

We prioritize a **thin vertical slice** early (playable loop + persistence + minimal UI), then widen **authoring** and **additional rule sets**, then **networking** and **polish**. Highest-risk items (network protocol, cross-session identity) are staged after the core session and serialization paths are stable.

API ownership uses **primary** (lead for design and integration) and **secondary** (reviews, adjacent features). We reconfirm responsibilities at each sprint kickoff.

---

## Rough timeline

| Sprint | Focus | Deliverables (expected) |
|--------|--------|-------------------------|
| **1** | War skeleton | Playable **War** loop: load a game description from **JSON**, run deal/compare rounds through the session coordinator and rule strategy, minimal table UI. |
| **2** | Authoring + Blackjack | Authoring supports **card attribute** editing; **Blackjack** rule strategy (hit/stand, dealer script, bust/blackjack outcomes) integrated with existing model and engine APIs. |
| **3** | Extensions | **Challenging:** networked players (shared or synchronized state, reconnect policy TBD). **Uno**-style **matching** rule strategy prototype. |
| **4** | Polish | **Seven** custom games as scoped in the backlog, plus the **“Duke-opoly”** mod (house rules / asset variant bundled as authored content). Final integration, UX, and demo prep. |

**Extensions (tracked across sprints):** artificial players, persistent profiles/balances, help/rules reference; **networked play** is the primary “challenging” extension in Sprint 3.

---

## API responsibility matrix

Areas refer to `doc/plan/api/` (engine, game model, game rules, authoring, player runtime, persistence, plugin/event, UI rendering).

| Teammate | Primary API focus | Secondary API focus |
|----------|-------------------|---------------------|
| **Carrie Hang** | Engine / session lifecycle | Authoring → compiled spec handoff |
| **Michael Lei** | Game rules + registry / plugins | Game model (state shape) |
| **Andrew Li** | Player runtime (intents, betting flow) | Game rules (bet validation hooks) |
| **Michael Setji** | Game rules (player decision paths) | Player runtime (action mapping) |
| **Brian Chen** | Game rules (dealer / resolution) | Engine (phase transitions) |
| **Ashley Ruan** | UI rendering | Player runtime (enablement, feedback) |
| **Lydia Jung** | Persistence + navigation | Engine (`replaceState`, undo boundaries) |
| **Allen Yao** | Multiplayer / seats / bots | Engine (turn order), event bus |
| **Larry (LLM)** | Test scaffolding, JUnit, concrete class PRs | QA scenarios vs. published APIs |

---

## Sprint 1 — use case ownership (War skeleton)

Aligned to `doc/BACKLOG.md` themes but scoped to **War** so everyone has an on-ramp before Blackjack complexity.

| Person | Sprint 1 responsibilities (use cases / outcomes) |
|--------|--------------------------------------------------|
| **Carrie Hang** | Start session from loaded spec: correct initial phase, players/seats, and deck zones for War. |
| **Michael Lei** | Register **War** rule strategy; implement compare-and-collect round resolution behind the rules API. |
| **Andrew Li** | Stub chip/balance display if present in JSON; ensure betting phase is skipped or no-op for War without breaking APIs. |
| **Michael Setji** | Map “continue / next round” intents to session actions (minimal branching for War). |
| **Brian Chen** | Tie-break and multi-step compare policy (if spec’d); hand off resolution to engine events. |
| **Ashley Ruan** | Render two (or more) face-up zones and simple animations from model updates. |
| **Lydia Jung** | Load JSON into a compiled game / state; save optional mid-session snapshot for demo. |
| **Allen Yao** | Single-player and hot-seat turns; enforce whose action is accepted when multiple seats exist. |
| **Larry** | Unit tests for War rules and engine edge cases (empty draw pile, invalid actor). |

Later sprints reuse the same headings with **Blackjack** and **Uno** use cases from the backlog; we will refresh this table at each sprint planning meeting.
