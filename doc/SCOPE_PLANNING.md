# OOGA Scope Plan Discussion
## FUN Team Name
Bet308

## Student Names
Brian Chen, Michael Setji, Ashley Ruan, Andrew Li, Michael Lei, Lydia Jung, Allen Yao, Carrie Hang


### Project Goals

We work in the **card games** space with a **betting** theme (stakes on games where wagering is already central). **Board games and other non-card titles are out of scope.**

**Games we may implement:**

- Blackjack
- Set
- Ultimate Poker
- High/Low

**Against bot / other players:**

- Texas Hold’em
- PLO
- Omaha Hi-Lo Poker (harder logic to implement)
- Pineapple
- UNO (Crazy 8)
- Tractor
- Guandan Poker
- Landlord
- Love Letter (this is prolly hard)


### Project Emphasis

- Backend logic framework to make the program flexible to various card decks, rules, number of players
- AI-driven bots for each of the games that we create
- Networked players—player accounts and balances that persist across multiple sessions

### Data files (JSON)

We standardize on **JSON** for portable data the apps read and write:

- **Game definitions** produced by the authoring tool (rules config, deck/card attributes, zone layout metadata) and loaded by the player to start a session
- **Saved games** (mid-session snapshots of state, with a schema version for compatibility)
- **Optional auxiliary data** such as bot strategy tables when those are data-driven

Human-readable resources (e.g. rules text for the help panel) stay separate; interchange between tools and the runtime for structured game data is **JSON**, not a binary format.

### Project Extensions

**Basic:**

- Artificial players
- Player profiles (save game/player data across sessions)
- Help system

**Challenging:**

- Networked players


### Sprint Progress Goals

Progress details and API ownership live in `doc/SPRINT_MILESTONES.md`. At a high level:

- **Sprint 1:** Core APIs plus an **end-to-end Blackjack** experience in a **working** state: **JSON** (or bundled) game description, full round flow from **bet through dealer resolution and payouts**, minimal but real UI; see `doc/SPRINT_MILESTONES.md`
- **Sprint 2:** **All games** the team plans to deliver are **working** in the **player runtime** (each playable end-to-end with **JSON**/bundled data as designed). Authoring can lag; focus is **complete player coverage** for the scoped titles.
- **Sprint 3:** **Authoring environment** is **fully usable** (edit specs, decks, rules config, validate, **JSON** export/load). **Extensions** ship here: **basic** (AI players, profiles/save across sessions, help) and **challenging** (e.g. **networked** players), aligned with **Project Extensions** below.
- **Sprint 4 / complete:** Polish, UX, bugfix buffer, and demo prep for the **card games** above—see `doc/SPRINT_MILESTONES.md`
