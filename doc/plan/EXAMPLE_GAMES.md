# Example games

We use **three** titles that differ in rules, phases, and deck shape while reusing the same session, container, and **Rule** abstractions. They are illustrative: other ships from `doc/SCOPE_PLANNING.md` still map into the same design.

## Game 1: Blackjack

**Idea:** Patrons try to approach a target total without exceeding it; a **dealer** follows a fixed drawing policy; legal actions include hit, stand, and optionally split, double, surrender, insurance—depending on configuration.

**Functionality:**

- **Accumulation:** Hand value from multiple cards with soft/hard ace handling.
- **House actor:** Dealer with scripted end-of-round behavior; hole card; payouts vs. patrons.
- **Bust / blackjack:** Thresholds and natural-21 handling drive resolution and **round history**.

**Why we chose it:** It stresses **betting phases**, **validation** (what is legal when), **multi-hand** (split), and **deterministic dealer** logic—core to our engine + rules split.

## Game 2: Poker

**Idea:** We mean **poker** in the usual sense (e.g. Texas Hold’em–style as a concrete instance): multiple **betting rounds**, **community cards**, **hole cards**, and **showdown** via a hand-ranking order.

**Functionality:**

- **Street-based play:** Phases advance by betting round (pre-flop → flop → turn → river → showdown), not only by “one card per turn” like Blackjack.
- **Shared zones:** Community cards live in **named containers** visible to all eligible players.
- **Pot and side pots:** Chip flow can depend on all-in branches; resolution compares **evaluated hands**, not a single numeric “bust threshold.”

**Difference from Blackjack:**

- Poker emphasizes **multi-stage betting** and **partial information** + **ranking functions**; Blackjack emphasizes **one player vs. dealer** totals and **fixed dealer script**.

## Game 3: UNO

**Idea:** Players **shed** cards by **matching** color, rank, or symbol on the up-card; **special** cards change direction, skip, draw, or wild-color rules; first to empty hand wins the round (house rules vary for scoring).

**Functionality:**

- **Non-standard deck:** Colors, numbers, and action card types—not a straight 52-card rank/suit model.
- **Top-of-discard matching:** Legality is **pattern match** + **wild** declarations, not numeric hand value.
- **Turn structure:** Draw, play, or challenge flows differ from casino hole-card or poker street models.

**Difference from Blackjack and Poker:**

- **Deck and legality** are attribute-driven (**GameElement**); **zones** center on draw pile + discard “pile” + hands; **resolution** is per-round scoring, not blackjack payouts or a single pot showdown (unless you configure a variant that way).

## What these examples prove about our abstractions

| Concern | Blackjack | Poker | UNO |
|--------|-----------|-------|-----|
| **Rule strategy** | Accumulation vs. dealer; bust; payouts | Streets; pot; hand ranking | Match/shed; special-card effects |
| **GameElement** | Rank/suit + ace semantics (attributes) | Rank/suit + board texture | Color, symbol, action type (attributes) |
| **CardContainer** | Hands, draw, dealer, split hands | Hole hands, board, muck, pots | Hands, draw pile, discard |
| **Session coordinator** | Phases: bet → play → dealer → resolve | Phases: deal streets → bet loops → showdown | Phases: play/ draw / wild color choice |

Together, **Blackjack**, **poker**, and **UNO** show that one **Rule** surface and a shared **model** (opaque card ids + **zones** + **phase**) can host **accumulation**, **multi-round betting + evaluation**, and **matching/shedding** mechanics without the session core encoding any one genre.
