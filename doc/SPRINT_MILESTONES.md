# Sprint milestones and ownership

## How we manage scope

We prioritize a **thin vertical slice** first: **Sprint 1 delivers end-to-end Blackjack** (working betting-to-payout loop + minimal UI + **JSON** load path). **Sprint 2** brings **all planned player-facing games** to a **working** state in the runtime. **Sprint 3** delivers the **authoring environment** end-to-end plus **project extensions** (basic and challenging—see `doc/SCOPE_PLANNING.md`). **Sprint 4** is **polish** and **demo** prep (no new game genres; **card games** only—see `doc/SCOPE_PLANNING.md`). Highest-risk items (authoring validation, network sync) land when their sprint begins.

**Data on disk:** Game descriptions from authoring and **saved sessions** use **JSON** (`.json`) as the shared interchange format—see `doc/SCOPE_PLANNING.md`.

API ownership uses **primary** (lead for design and integration) and **secondary** (reviews, adjacent features). We reconfirm responsibilities at each sprint kickoff.

---

## Rough timeline

| Sprint | Focus | Deliverables (expected) |
|--------|--------|-------------------------|
| **1** | **Blackjack (end-to-end)** | **Working vertical slice:** load a **Blackjack** game from **JSON** (or bundled default spec), run full rounds—**betting → deal → player actions (hit/stand at minimum) → dealer draw → payouts → new round**—through the session coordinator, **Blackjack** rules, and a **minimal but functional table UI**. Split/insurance/double can be staggered inside Sprint 1 if time allows; core loop must be demoable. |
| **2** | **All games (player)** | Every game the team has **committed to ship** (see `doc/SCOPE_PLANNING.md` and `doc/BACKLOG.md`) runs **end-to-end** in the **player**: load from **JSON**/bundled specs where applicable, playable rounds, stable UI per title. **Authoring** may still be minimal or developer-assisted; priority is **runtime completeness**. |
| **3** | **Authoring + extensions** | **Authoring environment** is **working**: create/edit **GameSpec**, card attributes, rule knobs, zones/layout hints, validate, and export/load **JSON** for the player. **Extensions** in scope: **basic** (AI players, profiles/persistence across sessions, help) and **challenging** (e.g. **networked** players)—integrated without breaking Sprint 2 games. |
| **4** | Polish | UX pass, performance and bugfix buffer, **demo** and documentation prep for the **card games** in `doc/SCOPE_PLANNING.md`. Optional: extra **JSON**-driven rule variants or skins for titles already in scope. No new major feature milestones—finish residual work from earlier sprints only. |

**Extensions (Sprint 3):** See **Project Extensions** in `doc/SCOPE_PLANNING.md` (artificial players, profiles, help system, networked players, etc.). Authoring is **part of Sprint 3**, not a stretch goal.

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

## Sprint 1 — use case ownership (Blackjack, end-to-end)

Goal: **`doc/BACKLOG.md`** scenarios for **Blackjack** through a **complete playable round** (setup, bet, deal, play, dealer, settle, repeat). Deliverable is a **working state** demo, not a stub ruleset.

| Person | Sprint 1 responsibilities (use cases / outcomes) |
|--------|--------------------------------------------------|
| **Carrie Hang** | Load **Blackjack** from **JSON** (or default spec): **`BETTING`** phase, dealer + player seats, deck/zones (e.g. UC-01–06 themes). |
| **Michael Lei** | Register **Blackjack** rules; **`setupDeck`**, validation, **`applyAction`**, **`resolveRound`** for the core loop (natural 21, bust, basic payouts). |
| **Andrew Li** | **Betting:** place/adjust bet, table min, balance checks; commit before deal (UC-07–12 subset as needed for E2E). |
| **Michael Setji** | **Player actions:** **hit / stand** wired to engine (keyboard + buttons); split/double/surrender if team pulls them into Sprint 1. |
| **Brian Chen** | **Dealer:** hole card reveal, draw-to-threshold, **push / bust / blackjack** resolution with engine events (UC-19–24 themes). |
| **Ashley Ruan** | **Table UI:** cards face-up/down, deal motion, active player highlight, controls match phase (UC-25–30 subset). |
| **Lydia Jung** | **JSON** game/session path: load spec for startup; optional save/restore if time (UC-31–32 themes). |
| **Allen Yao** | **Seats & turns:** lobby/player count, **`activePlayerId`** enforcement, optional single bot seat deferred if it blocks E2E. |
| **Larry** | **JUnit** for **Blackjack** rules + engine (bust, invalid action, dealer resolution, empty deck if applicable). |

**Sprint 2** onward broadens to the full game list; **Sprint 3** adds authoring + extensions. We refresh this table each sprint planning meeting.
