# Design Plan

## Design goals: encapsulation and flexibility

We aim to **encapsulate mechanics**—how cards move between containers, how order of play advances, and how a session moves from setup through resolution—while keeping **rules and data representations flexible**. Concretely:

- **Encapsulated (stable):** Turn ownership, phase sequencing, and the pipeline from “user intent → validated change → updated shared state” live behind a single coordinator so new games do not reimplement session control.
- **Flexible (open):** What counts as a legal move, how hands are valued, how payouts work, and what attributes a “card” carries are all supplied by pluggable rule strategies and configurable data, not by the coordinator’s internals.

The coordinator is **closed for modification** for those mechanical concerns but **open for extension**: new games attach new rule strategies and data shapes without editing the core session loop.

## Architecture: what is closed vs. open

We use a **Model–View–Controller-style separation**:

- **Model:** Holds authoritative state (players, zones, hands, phase). It is shared vocabulary for every feature.
- **Controller / engine:** Owns turn-based transitions, delegates validation and state mutations to the active rule strategy, and publishes events so other layers react without tight coupling.
- **View (player app):** Renders state and forwards intents; it does not encode game outcomes.

We **avoid duplication** between tools by sharing a **common data and loading contract**: both the authoring environment and the player runtime read the same logical description of a game (identity, rule configuration, deck definitions, and layout hints) so one specification can be edited, saved, and then loaded for play without parallel definitions.

## Primary abstractions

| Abstraction | Role |
|-------------|------|
| **GameElement** | Generic playable element (identity + attributes), so standard and custom decks share one representation. |
| **CardContainer** | Named holder of elements (hand, draw pile, discard, grid), so movement and layout are uniform across games. |
| **Rule** | Strategy object for legality and outcomes: setup, validate move, apply move, resolve round. |

Together, these capture **commonalties** (state + containers + session loop) and **differences** (comparison vs. accumulation vs. trick-taking), aligned with the detailed contracts in `doc/plan/api/`.

## Module relationships

The diagram below shows how programs and shared APIs relate. Arrows read as “depends on” or “consumes.”

```mermaid
flowchart LR
  subgraph Authoring["Authoring tool"]
    AEdit[Edit game spec]
    ACompile[Compile / validate spec]
  end

  subgraph Shared["Shared contracts"]
    DataAPI[Game description and model API]
    RulesAPI[Rule strategy API]
    Events[Event and registry API]
  end

  subgraph Player["Player runtime"]
    View[View layer]
    Adapter[Intent and session adapter]
  end

  subgraph Core["Session core"]
    Engine[Session coordinator]
    Model[Authoritative state]
  end

  subgraph Persist["Persistence"]
    Persistence[Save load undo]
  end

  AEdit --> ACompile
  ACompile --> DataAPI
  View --> Adapter
  Adapter --> Engine
  Engine --> Model
  Engine --> RulesAPI
  Engine --> Events
  RulesAPI --> Model
  Persistence --> Model
  Persistence --> Engine
```

Persistence (save, load, undo) attaches to the same **Model** and **session** boundary so replay and inspection tests can run without the view.

## Basic and extended functionality

- **Basic:** Artificial players, profiles and balances across sessions, in-app help—all sit behind the same event and data boundaries so they do not fork the session core.
- **Extended (e.g. networked play):** Remote players are additional sources of intents feeding the same coordinator; serialization of the **Model** and deterministic rule application keep a single source of truth.

This plan stays at the level of **responsibilities and abstractions**; type-level detail lives in `doc/plan/api/` without requiring the core session loop to change when new games are added.
