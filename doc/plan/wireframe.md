## Wireframe

### Splash Screen

![Bet308 main menu — Play Game / Make Game](<wireframe_images/Screenshot 2026-03-27 at 4.18.30 PM.png>)

### Game Loading Screen

![Select your game — game choice, bet amount, players, Start Game](<wireframe_images/Screenshot 2026-03-27 at 4.15.44 PM.png>)

### Gameplay Interface

![Game display window — table, players panel, betting, controls](<wireframe_images/Screenshot 2026-03-27 at 4.15.57 PM.png>)

### Custom Game Building Interface

![Build custom game — template, customizations, Save / Compile / Load into Engine, preview](<wireframe_images/Screenshot 2026-03-27 at 4.16.11 PM.png>)

### Flowchart

![Application flowchart](<wireframe_images/flow chart-1.png>)

### Erroneous Situations

Each item below matches one teammate sad path in `doc/TEST_PLAN.md` (human teammates **Error 1–8**, **Larry** **Error 9**). For wireframes, show the **same screen** with a callout or second frame where the message appears.

#### Error 1: Carrie — invalid game spec (e.g. missing `gameId`)

- **Screen:** Custom Game Building Interface.
- **Actions:** Open **Make Game** from the splash → choose a template (e.g. BlackJack) → leave **Game ID** (or another required field in **Customizations**) empty or fill invalid values → click **Compile** or **Load into Engine** (or **Save** if validation runs on save).
- **Reported to user:** Banner or list above **Customizations**, and/or inline text under the bad field (e.g. “Cannot compile: `gameId` is required.”). **Compile** / **Load into Engine** does not succeed; preview may stay empty or disabled until fixed.

#### Error 2: Andrew — bet exceeds balance

- **Screen:** Game Loading Screen (initial bet) and/or Gameplay Interface (in-round bet).
- **Actions:** Note **Current Balance** (or **Current Remaining Balance**) → type a **Bet Amount** larger than that balance → click **Place Bet** (when the button becomes enabled for the current phase).
- **Reported to user:** Inline message next to the bet field or a short toast (e.g. “Insufficient chips.”). Bet is not applied; balance display unchanged.

#### Error 3: Michael — action on the wrong / inactive hand

- **Screen:** Gameplay Interface (table + hand actions).
- **Actions:** Enter a round where the player has **split** or multiple hands → with turn on **Hand B**, click **Hit** or **Stand** on **Hand A** (or use a control bound to the inactive hand).
- **Reported to user:** Modal or pop-up over the **Game display window** (per wireframe note for illegal moves): e.g. “That hand isn’t active right now.” Active hand stays the same; no card is dealt.

#### Error 4: Brian — cannot resolve round yet

- **Screen:** Gameplay Interface (and optionally Preview in Custom Game Building if the same engine runs there).
- **Actions:** While at least one player has not finished (still hitting/standing), trigger whatever UI ends the round early—e.g. a **Force end round** / debug control, or an invalid **Reset** / flow if your design ties resolution to that button—or attempt an action the engine treats as “resolve now.”
- **Reported to user:** Banner or modal: e.g. “Cannot finish the round yet—waiting for other players.” or “Invalid game state.” No payout / resolution until rules allow.

#### Error 5: Ashley — unknown `cardId` / missing card artwork

- **Screen:** Gameplay Interface (and/or Preview window while testing a custom game).
- **Actions:** Start or continue a session that references a card the asset resolver does not know → deal or reveal so that card appears on the table.
- **Reported to user:** Placeholder graphic on that card slot (grey box, “?”) and optional tooltip or small label: “Missing artwork for this card.” Rest of the table still renders.

#### Error 6: Lydia — bad save file / schema mismatch (and optional: nothing to undo)

- **Bad file — Screen:** Game Loading Screen (**Load from file** in the game dropdown → file picker).
- **Actions:** Choose **Load from file** → pick a save whose **schema version** does not match the app → confirm open.
- **Reported to user:** Dialog or banner: e.g. “This save file is from an unsupported version and cannot be loaded.” Session does not replace current state.

- **Undo empty — Screen:** Gameplay Interface (add an **Undo** control next to **Start / Pause / Reset** if not already drawn).
- **Actions:** With an empty undo stack, click **Undo**.
- **Reported to user:** Button disabled and tooltip “Nothing to undo.” or a short toast if click still fires.

#### Error 7: Michael Lei — unknown / unregistered game type

- **Screen:** Game Loading Screen and/or Custom Game Building Interface (template list).
- **Actions:** Open the **Select Game…** / **Select game template** dropdown → choose an entry whose rules id is not registered (e.g. stale “Poker” stub) → click **Start Game** or **Compile** / **Load into Engine** depending on flow.
- **Reported to user:** Banner under the dropdown or dialog: e.g. “This game type isn’t available.” Selection may reset or stay with the message visible; session does not start.

#### Error 8: Allen — action out of turn

- **Screen:** Gameplay Interface (**Players** panel + table actions).
- **Actions:** Multi-seat or hot-seat session → when the highlight / turn indicator is on **Player 2** (or a bot), the human at **You** clicks **Hit** or **Stand** anyway.
- **Reported to user:** Toast or pop-up: e.g. “It’s not your turn.” **Players** panel keeps showing the current seat as active; the illegal action is not applied.

#### Error 9: Larry (LLM teammate) — missing action payload where rules require it

- **Maps to test plan:** LR2 *(sad)* — `Optional.empty()` / null payload where rules require an amount (`ActionPayload` contract).
- **Screen (player-facing):** Game Loading Screen and/or Gameplay Interface — same **Bet Amount** + **Place Bet** flow as Andrew’s error, but triggered by **no usable amount** (empty field, cleared input, or zero if your rules forbid it) while the phase requires a bet.
- **Actions:** During a phase where **PLACE_BET** must include an amount → leave **Bet Amount** blank (or enter a disallowed empty-equivalent) → click **Place Bet**.
- **Reported to user:** Inline under the field or toast: e.g. “Enter a bet amount.” or engine-backed “Invalid action: missing bet amount.” No bet is recorded; balance unchanged.
- **Automation angle (optional wireframe):** A small **CI / test report** or **JUnit** summary frame showing a failing contract test for “payload required,” documenting the same failure path Larry’s regression suite guards—only needed if the assignment wants Larry’s error shown outside the game UI.
