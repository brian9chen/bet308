# Sprint Milestones and Ownership

## Project management and prioritization plan

We prioritize a thin vertical slice first, then broaden game coverage, then complete extension features, and finally finish with integration polish and demo hardening.

Priority order:
1. **Core playable loop** (engine + rules + player runtime + UI for Blackjack).
2. **Runtime completeness** for all games we commit to ship.
3. **Authoring and extension capabilities** (AI bots, AI suggestions, profiles/help, multiplayer).
4. **Stability and demo readiness** (bug fixing, UX cleanup, test depth, fallback behavior).

**Data interchange standard:** game definitions and saved sessions use **JSON** (`.json`) across authoring/player/persistence flows.

We assign each API area with **primary** ownership (lead implementation + integration) and **secondary** ownership (review + adjacent support). We repeat ownership and highest-priority feature assignment at the beginning of each sprint.

---

## Rough timeline (Mar 26 to end of April)

| Sprint | Dates (target) | Focus | Deliverables (expected) |
|--------|----------------|-------|-------------------------|
| **1** | **Mar 26 - Apr 1** | **Blackjack vertical slice** | End-to-end Blackjack working: load JSON or bundled spec, betting, deal, hit/stand, dealer resolution, payout, next round, minimal functional table UI, and core tests. |
| **2** | **Apr 2 - Apr 8** | **All planned games in player runtime** | All planned titles runnable end-to-end in player runtime with stable phase/action flow per game; strengthen shared model/rules abstractions and test coverage. |
| **3** | **Apr 9 - Apr 16** | **Authoring + AI extension APIs** | Authoring environment usable (create/edit/validate/export/import `GameSpec` JSON). Add API wiring for AI bots and AI suggestions, including an LLM adapter boundary with deterministic fallback strategies. |
| **4** | **Apr 17 - Apr 24** | **Multiplayer + integration hardening** | Multiplayer foundation (session join/seat sync, remote action submission path, disconnect/error handling baseline) integrated with engine/event APIs; AI suggestion/bot flows tested in at least one shipped game. |
| **Final buffer** | **Apr 25 - Apr 30** | **Polish and demo readiness** | Bugfix and UX pass, documentation cleanup, regression tests, fallback behavior for network/API failures, and demo rehearsal for committed scope. |

---

## Extension features we plan to include

- **Artificial players (bots)** for supported games.
- **AI move suggestions** for human players (hint/recommendation mode).
- **LLM integration wiring** through a dedicated adapter API so model-specific code stays outside rules/engine.
- **Player profiles and persistence across sessions**.
- **Help system** (rules/help content surfaced in UI).
- **Networked multiplayer** (challenging extension).

---

## API responsibility matrix

Areas refer to `doc/plan/api/` (engine, game model, game rules, authoring, player runtime, persistence, plugin/event, UI rendering), plus extension APIs for AI and multiplayer integration.

| Teammate | Primary API focus | Secondary API focus |
|----------|-------------------|---------------------|
| **Carrie Hang** | Engine / session lifecycle | Authoring to compiled-game handoff |
| **Michael Lei** | Game rules + registry / plugins | Game model state shape |
| **Andrew Li** | Player runtime (intents, betting flow, hint UI hooks) | Game rules validation hooks |
| **Michael Setji** | Game rules (player decision paths) | Player runtime action mapping |
| **Brian Chen** | Game rules (dealer / resolution) | Engine phase transitions |
| **Ashley Ruan** | UI rendering | Player runtime enablement/feedback |
| **Lydia Jung** | Persistence + navigation + profiles | Engine restore/undo boundaries |
| **Allen Yao** | Multiplayer / seats / bots / AI integration plumbing | Engine turn order + event bus |
| **Larry (LLM teammate)** | Test scaffolding, JUnit, API contract tests | QA scenarios against published APIs |

---

## Sprint 1 specific use case ownership (first week of coding)

Goal for Sprint 1: deliver a complete playable Blackjack round (setup, betting, deal, player actions, dealer resolution, payout, replay) in a working state.

| Person | Sprint 1 responsibilities (use cases / outcomes) |
|--------|--------------------------------------------------|
| **Carrie Hang** | Load Blackjack from JSON/default spec; initialize `BETTING` phase, seats, and deck/zones (UC-01 to UC-06 themes). |
| **Michael Lei** | Register Blackjack rules; implement `setupDeck`, action validation/application, and round resolution for natural 21/bust/basic payouts. |
| **Andrew Li** | Betting interaction flow: place/adjust/commit bets with min-table and balance checks (UC-07 to UC-12 subset needed for E2E). |
| **Michael Setji** | Player turn actions: hit/stand wiring, with split/double/surrender as stretch if core loop is stable. |
| **Brian Chen** | Dealer turn execution and settle outcomes: reveal, draw policy, push/bust/blackjack outcome handling. |
| **Ashley Ruan** | Table UI baseline: card rendering (face-up/down), active player highlight, action controls by phase. |
| **Lydia Jung** | JSON load/start path and optional save/restore scaffolding if it does not block Sprint 1 E2E. |
| **Allen Yao** | Seats/turn-order enforcement and single-session action ownership (`activePlayerId` gating). |
| **Larry** | JUnit coverage for Blackjack rules/engine integration (invalid action, bust, dealer resolution, payout path). |

At the start of each subsequent sprint, we will repeat this process and reassign the highest-priority use cases based on remaining scope and risk.
