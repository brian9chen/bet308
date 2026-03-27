# Example Data Files

## Overview

These files define game configurations for the OOGASalad system using a JSON-based format.

Each file represents a complete game specification that can be loaded by the engine without modifying any code.

The data files are designed to align with the core abstractions outlined in EXAMPLE_GAMES.md:
- GameElement (cards defined by attributes)
- CardContainer (zones such as hands, draw piles, discard piles)
- Rule strategy (configured behavior, not hardcoded logic)
- Session phases (define game flow)

---

## Common Structure

Each game configuration includes:

- `gameId`: Unique identifier
- `displayName`: Name shown in UI
- `players`: Player constraints and setup
- `deck`: Definition of card elements using attributes
- `zones`: Named containers used during gameplay
- `phases`: Ordered list of game phases
- `rules`: Rule configuration that determines behavior

---

## Design Goals

These data files demonstrate:

- Flexibility: Different games use the same structure
- Extensibility: New games can be added without code changes
- Abstraction: No game-specific logic is hardcoded in the engine

The engine interprets these files through the GameSpec → GameRules pipeline.