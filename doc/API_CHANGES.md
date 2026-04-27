## OOGASalad API Changes
### Team 02
### Brian Chen, Michael Setji, Ashley Ruan, Andrew Li, Michael Lei, Lydia Jung, Allen Yao, Carrie Hang

### Changes Made

#### API #1: GameSessionPresenter Constructor

 * Method changed: `GameSessionPresenter(GameplaySession session, String playerHint, String definitionPathHint, ...)` to `GameSessionPresenter(GameplaySession session, String playerHint, ...)`

   * Why was the change made?
     We had a leaky abstraction where the view was relying on a filesystem path to figure out how to lay out the table. This was brittle and didn't make sense for games loaded over the network.

   * Major or Minor (how much they affected your team mate's code)
     Major. This touched every entry point for starting a game, including local play, network play, and the authoring preview.

   * Better or Worse (and why)
     Better. The layout is now pulled directly from the GameDefinition metadata. This makes the presenter agnostic of where the game data actually comes from.


#### API #2: AuthoredGameEngine Dependency Injection

 * Method changed: `AuthoredGameEngine(GameDefinition definition, List<String> playerNames, Random random)` to `AuthoredGameEngine(GameDefinition definition, List<String> playerNames, Random random, LLMClient llmClient)`

   * Why was the change made?
     We wanted to add support for AI decisions and advice powered by LLMs without baking a specific network implementation into the core engine.

   * Major or Minor (how much they affected your team mate's code)
     Major. It required updating the engine instantiation in the client to inject the proper client (or a null/mock version).

   * Better or Worse (and why)
     Better. It follows dependency inversion principles. The core engine stays clean of network dependencies, and we can swap out different LLM providers easily.


#### API #3: Authoring Session Logic Migration

 * Method changed: Delegated I/O and validation from `AuthoringView` to `AuthoringSession`.

   * Why was the change made?
     The view was doing too much heavy lifting, like writing files and running validators. We needed to pull that logic out to make it testable and keep the UI code focused on just the interface.

   * Major or Minor (how much they affected your team mate's code)
     Major. This was a significant internal refactor of how the authoring tool handles state and saving.

   * Better or Worse (and why)
     Better. It provides a much cleaner separation of concerns. The authoring logic can now be tested without spinning up a JavaFX environment.


#### API #4: Deck Generation Logic

 * Method changed: Removed `StandardPlayingCards.singleDeckOrdered()` in favor of data-driven templates.

   * Why was the change made?
     Having "standard" cards hardcoded in Java was a bottleneck. We wanted to make sure the engine was truly data-driven so the authoring tool could define any kind of card (Uno, Pokemon, etc.) without engine changes.

   * Major or Minor (how much they affected your team mate's code)
     Minor. It mostly affected some unit tests that were relying on those static helpers.

   * Better or Worse (and why)
     Better. It forces us to treat all game components as data, which is the whole point of the OOGASalad project.


#### API #5: GameState Extension for Battlers

 * Method changed: Added `battleRoster()` to `GameState`.

   * Why was the change made?
     To support games like Pokemon where cards have persistent stats like HP and status effects that need to be tracked outside of the basic card attributes.

   * Major or Minor (how much they affected your team mate's code)
     Major for the engine's scope, but minor for existing games since they can just ignore the empty roster.

   * Better or Worse (and why)
     Better. It shows the engine is flexible enough to handle more than just traditional poker or trick-taking games.

