# oogasalad
## TEAM NAME
## NAMES


This project implements an authoring environment and player for multiple related games.

### Timeline

 * Start Date: 

 * Finish Date: 

 * Hours Spent:



### Attributions

 * Resources used for learning (including AI assistance)
 
 * Resources used directly (including AI assistance)


### Running the Program

 * Main class:

 * Data files needed: JSON game specifications (authoring output) and optional JSON save files; place examples under `data/` as needed.

 * Interesting data files: `.json` bundles describing rules, decks/zones, and layout; any packaged bot or config JSON the README should mention by path.

 * Key/Mouse inputs: standard UI controls (buttons, chip tray, etc.); see **Gameplay cheat keys (local only)** below.

#### Gameplay cheat keys (local only)

While playing, **local** (single-player / vs AI) sessions support optional keyboard cheats for testing and demos. Hold **Shift** and press the key. These keys do **nothing** in **networked** multiplayer, where the server is authoritative over chip balances.

| Keys | Effect |
|------|--------|
| Shift+C | Add 500 chips to your balance |
| Shift+X | Remove 500 chips (balance cannot go below 0) |
| Shift+R | Set balance to 10,000 |
| Shift+D | Double your current balance |
| Shift+B | Set balance to 0 (“go broke”) |

Implementation: `game-client/src/main/java/oogasalad/view/play/CheatKeyHandler.java` (wired from `GameSessionPresenter` on the game scene).



### Notes/Assumptions

 * Assumptions or Simplifications:

 * Known Bugs:

 * Features implemented:

 * Features unimplemented:

 * Noteworthy Features:



### Assignment Impressions


