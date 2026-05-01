# DESIGN Document for Oogasalad
### Bet308
### Brian Chen, Michael Setji, Ashley Ruan, Andrew Li, Michael Lei, Lydia Jung, Allen Yao, Carrie Hang


## Team Roles and Responsibilities

* Brian Chen

    I helped guide discussions and make sure we were aligned on the goals for each sprint. I worked mostly in the backend game-core module, but helped with fixes/refactors/implementations across the repository.  In the first few sprints, I was in charge of developing the Card, Deck, Hand, etc. objects. I then worked on developing the infrastructure to support AI features in the game, particularly AI players for all different types of multiplayer games. Finally, I helped extend multiplayer so it could support more than 2 players and also work across both UNO and Poker. I also worked on misc. features like cheat keys, themes, etc. Toward the end of the sprint, I led a refactoring effort to reorganize large packages into smaller ones and increase testing coverage in the backend module.

* Michael Setji

* Allen Yao

    On the team and project management side of things, I led discussions about design and features and helped ensure that the project stayed on track. On the technical side, I worked across several domains. I helped with the blackjack game initially and implemented the betting system with chips that we've continued to use. I also redesigned the project significantly as a proof-of-concept for one of our design options, though we did not end up going down that route. Later, I helped with miscellaneous features, such as building out the foundation for multiplayer networked games. In the final sprint, I took on a large refactoring role, going through each of the 5 SOLID principles and looking for any potential violations in our codebase. 

* Carrie Hang

    I focused on initial core game-engine architecture and helped drive the transition to the data-driven runtime, specifically around making the authoring environment more user-friendly by updating the matching rule condition. I also facilitated communication around design direction by driving discussions about the tradeoffs across proposals and syncing implementation decisions after team design discussions. On feature work, I partnered with Ashley on UNO (including card/action APIs and matching behavior). I also created the AI advice feature for poker and UNO, so players can ask LLM for advice on the next move. 

* Lydia Jung

* Michael Lei

    Early on I built the original hardcoded Blackjack rules to give the team a working vertical slice to play on top of. But I pushed for and refactored the project to a fully data driven engine, deleting the hardcoded rules I had just written and replacing them with a generic interpreter that runs games described entirely in JSON. From there I authored the JSON definitions for Blackjack, Poker, and UNO, built the loader and validator that go with them, and worked on the authoring environment panels and table integration. In the final sprint I shipped the LLM authoring feature end to end, where a user describes a game in plain English and the system generates, validates, and loads a playable JSON game.

* Andrew Li

    In the first few sprints I assisted Brian in developing the base of the repository. Later, I worked on redoing the authoring environment, making it more user friendly by removing all pseudo-code and inserting macro shortcuts for easier game development. I also fixed existing bugs and refactored existing architecture within the authoring environment (such as card effects - although I ran out of time on this). Since I implemented the login feature, I was also responsible for configuring our external database and deploying our server. Finally, I smoothed over some small UI bugs towards the final submission. Throughout the whole process, I constantly refactored both my own and other's code. 

* Ashley Ruan
    In the first sprint, I helped implement the first version of loading game rules and configuration from data files. I also worked on the first version of UNO with Carrie, including defining card effects and card comparison rules. Later on, I primarily worked on frontend, including card and deck rendering, reformatting the authoring environment to be more user-friendly via drag-and-drop elements, and visual and sound effects at the end of the game. In the last sprint, I wrote tests to increase testing line coverage.


## Design Goals

* Keep the project data-driven so built-in games and user-authored variants can be loaded from JSON rather than hardcoded into the client.

* Separate engine logic, JavaFX UI, and server-backed features so different parts of the team can work in parallel without tightly coupling their code.

* Make the architecture extensible enough to support new card games, alternate table layouts, AI help, and multiplayer without rewriting the core runtime.


#### How were Specific Features Made Easy to Add

* New games and variants are built around `GameDefinition` JSON files, which describe decks, zones, players, phases, procedures, parameters, and metadata in one shared format.

* New gameplay behaviors are expressed through reusable interpreter steps, procedures, expressions, and card effects, so many rule changes can be made by editing data instead of adding new engine classes.

* New UI looks and user-facing features are isolated behind themes, resource bundles, layout strategies, and client/server boundaries, which keeps presentation and infrastructure changes from leaking into the engine.


## High-level Design

The final system is organized as three cooperating modules. `game-core` contains the shared model, authoring schema, validation, interpreter, runtime state, and AI/advice abstractions. `game-client` contains the JavaFX application, authoring environment, table views, account/profile screens, and network client. `game-server` contains the HTTP/WebSocket backend for authentication, profile data, cloud saves, and multiplayer room management.

The most important design decision was moving from a “one game, one rules class” mindset to a declarative runtime. Instead of baking Blackjack, Poker, or UNO directly into the engine, the engine consumes authored `GameDefinition` data and executes phase/procedure steps through an interpreter. That let the same runtime power built-in games, variants, authoring previews, and network-loaded definitions.

#### Core Classes and Abstractions, their Responsibilities and Collaborators

* `GameDefinition` and the authoring model classes (`CardTemplate`, `DeckDefinition`, `ZoneDefinition`, `Phase`, `Procedure`, `Step`, `GameMeta`) form the shared contract between authoring, runtime loading, validation, and play. They are the source of truth for what a game is.

* `GameDefinitionLoader`, `GameDefinitionWriter`, and `GameValidator` own the JSON boundary. They load game definitions from disk, synthesize card templates from deck sources when needed, validate authored data, and write updated definitions back out for reuse by the client and authoring environment.

* `AuthoredGameEngine` is the main runtime session object for local/authored play. It owns the active `GameState`, starts phases, handles player actions, coordinates AI turns and AI advice, and exposes a session interface that the JavaFX client can render and control.

* `GameflowInterpreter`, `ExpressionEvaluator`, and `ActionExecutor` are the execution core behind `AuthoredGameEngine`. The interpreter walks through declarative `Step` objects, pauses on `askAction`, resumes with player input, evaluates conditions and expressions, and applies state-changing actions to the runtime model.

* `GameState`, `PlayerState`, `ZoneState`, and `CardInstance` are the authoritative mutable runtime model. The UI reads from these structures, but the engine and interpreter are responsible for mutating them.

* `SceneManager` is the main client-side coordinator. It manages navigation across authentication, splash/menu flow, gameplay, authoring, profile screens, and multiplayer entry points. It collaborates with `GameplaySessionLauncher`, `GameplaySessionManager`, `AccountSessionManager`, and `AuthoredGameplayCoordinator`.

* `AuthoringView` and `AuthoringSession` split authoring responsibilities cleanly. `AuthoringView` builds the JavaFX editor, while `AuthoringSession` handles file discovery, load/save behavior, deck synthesis, and validation so authoring logic stays testable and out of the view layer.

* `AuthoredTableView`, `GameSessionPresenter`, and `ActionPanelController` form the main gameplay presentation layer. They render zones and player state, choose seat/pot display strategies from layout metadata, translate available actions into controls, and keep the table reactive to engine state changes.

* `GameServerApp` is the composition root for backend features. It wires together the database, migrations, auth services, profile services, cloud-save services, and `GameRoomManager`, then exposes them through Javalin HTTP and WebSocket routes.


## Assumptions or Simplifications

* The project is optimized for card-game style experiences. The model is flexible, but the built-in macros, layouts, and UX assumptions are centered around games like Blackjack, Poker, and UNO rather than arbitrary genres.

* Authored behavior has to fit inside the supported JSON vocabulary of phases, steps, expressions, effects, and procedures. We intentionally do not allow arbitrary user code execution inside game definitions.

* Local guest play is treated as a first-class mode. Server-backed features such as login, cloud saves, and multiplayer enhance the experience, but the core gameplay loop does not require them.

* LLM-backed authoring and move advice are optional integrations. If an `API_KEY` is not configured, the app should still remain playable and the engine should still function with deterministic or no-AI fallbacks.

* The server is designed for project/demo scope rather than a production-scale public service. Simplicity and clear boundaries were prioritized over advanced deployment, matchmaking, and recovery features.


## Changes from the Original Plan

* We moved away from the original idea of having each game primarily own its own imperative rules class. The final design keeps some game-specific support code, but the main runtime behavior is driven by JSON-authored phases, procedures, and interpreter steps.

* The architecture expanded from a mostly single-application MVC plan into a multi-module system with `game-core`, `game-client`, and `game-server`. This gave us cleaner reuse across local play, authoring, and networked features.

* Authoring logic was refactored out of the JavaFX editor and into `AuthoringSession`. That change made file I/O and validation easier to test and kept the view focused on interface concerns.

* Table layout decisions stopped depending on filesystem paths and instead moved into `GameDefinition` metadata. That made presentation more robust for authored games and necessary for games loaded over the network.

* Deck generation became fully data-driven. Instead of relying on hardcoded standard-card helpers, the loader can synthesize card templates from deck source files and rank/value mappings.

* AI integration was added behind an injected `LLMClient` boundary. This let us add AI-assisted authoring, AI move suggestions, and smarter bots without making the core engine depend directly on a specific network API.


## How to Add New Features

#### Features Designed to be Easy to Add

* New game variants can be added by creating or editing a JSON `GameDefinition`, then loading it through the existing authoring/runtime pipeline. This is the main extension path for built-in variants and student-authored games.

* New reusable mechanics can be added by extending the interpreter/effect vocabulary or by registering new built-in procedures and macros. That keeps future rules work additive rather than forcing a rewrite of the engine.

* New table presentations can be added by introducing another layout strategy or view helper, while leaving the core `GameState` and engine untouched.

* New client polish features such as themes, localization entries, authoring panels, or profile fields can be layered on without changing the runtime contract for how games execute.

* New server-backed flows can be added by extending the API/client boundary around `GameServerApp` and `GameServerClient`, rather than embedding HTTP logic into gameplay code.

#### Features Not Yet Done

* A fully open third-party plugin system is still more of an architectural direction than a finished product. Extensibility today mostly comes from bundled registries, JSON definitions, and code-level additions inside the repo.

* Truly arbitrary user-authored rule scripting is not supported. The current design intentionally restricts authored behavior to the interpreter’s supported actions, effects, and expressions.

* The runtime hints at supporting broader game families, but the shipped content and authoring flow are still tuned to the project’s card-game focus rather than a general-purpose game engine.

* The multiplayer/backend path works for project goals, but there is still room for more robust reconnect handling, scalability, and long-lived production concerns if the system were expanded further.
