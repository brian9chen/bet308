# Example games

We use two games that differ sharply in logic while reusing the same session, container, and rule abstractions. They are illustrative: we may ship other titles first, but these two stress-test the design.

## Game 1: War (basic)

**Idea:** Two (or more) players each receive one card per comparison round; higher rank wins and takes the contested cards according to the variant’s rule text.

**Functionality:**

- **Comparison:** Outcomes depend on a simple ordering of ranks (and tie-breaking rules if any).
- **Turn order:** Strict rotation; each “play step” is minimal—reveal and compare rather than choose among many actions.

**Commonality with the framework:**

- Uses a **standard deck** and **named containers** (draw piles, hands, capture pile).
- The **session coordinator** still drives phases (e.g. deal → compare → collect → repeat) while **Rule** supplies what “compare” means.

## Game 2: Blackjack (complex)

**Idea:** Players try to approach a target total without exceeding it; a designated **Dealer** follows a fixed drawing policy; players choose among actions such as stand, draw, double, or split depending on configuration.

**Functionality:**

- **Accumulation:** Hand value is computed from multiple cards with soft/hard interpretations (e.g. ace handling).
- **Branching choices:** Human (and bot) decisions change the path within a round.
- **Non-player actor:** The Dealer is part of state and ordering but not a generic “seat” in the same sense as a patron.
- **Bust and payouts:** Exceeding the threshold or beating the Dealer’s final total resolves bets and round history.

**Difference from War:**

- War does **not** need accumulation to a threshold, **bust**, or a **house actor** with a scripted endgame sequence.
- Blackjack requires richer **validation** (what is legal when) and **resolution** (payouts, multiple hands per player).

## What these examples prove about our abstractions

| Concern | War | Blackjack |
|--------|-----|-----------|
| **Rule strategy** | Comparison-based resolution | Accumulation + branching + dealer script |
| **GameElement** | Rank (and suit) sufficient for ordering | Ranks and ace semantics; still attribute-driven |
| **CardContainer** | Piles and hands | Hands, hole cards, possibly split hands |
| **Session coordinator** | Same lifecycle hooks; different rule binding | Same hooks; heavier rule binding |

Together, **War** and **Blackjack** show that a single **Rule** interface can host both **comparison** and **accumulation** logic without the session core hard-coding either genre.
