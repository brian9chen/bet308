package oogasalad.model.engine;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import oogasalad.model.config.ActionComponents;
import oogasalad.model.config.AssembledGameRules;
import oogasalad.model.config.BettingComponents;
import oogasalad.model.config.DealComponents;
import oogasalad.model.config.GameAssemblyDescriptor;
import oogasalad.model.config.GameConfig;
import oogasalad.model.config.GameRulesAssembler;
import oogasalad.model.config.SettlementComponents;
import oogasalad.model.config.WinConditionComponents;
import oogasalad.model.rules.GameAction;
import oogasalad.model.rules.GamePhase;
import oogasalad.model.rules.GameRules;
import oogasalad.model.rules.GameTable;
import oogasalad.model.rules.ValidationResult;
import oogasalad.model.table.RulesTableState;
import oogasalad.util.ConfigLoader;
import oogasalad.util.JSONLoader;

/**
 * State machine driver.
 *
 * @author Carrie Hang
 * @author Ashley Ruan
 */
public class GameEngine implements StatePublisher, EventPublisher {

  private static final ConfigLoader DEFAULT_CONFIG_LOADER =
      () -> new JSONLoader().load("data/games/blackjack.json", GameConfig.class);

  private static final int DEFAULT_STARTING_BALANCE = 1000;

  private final List<StateListener> stateListeners = new ArrayList<>();
  private final GameEventPublisher eventPublisher;
  private final GameTable table;
  private final GameRules rules;
  private final Random random;
  private final GameConfig gameConfig;
  private final GameAssemblyDescriptor assemblyDescriptor;

  /**
   * Wires pre-built rules and table (e.g. from {@link oogasalad.model.config.GameFactory}). Uses a
   * placeholder {@link GameConfig} reference only to satisfy the {@code final} field; rules are not
   * re-derived from config.
   */
  public GameEngine(GameRules rules, GameTable table, Random random) {
    this(
        rules,
        table,
        random,
        new GameAssemblyDescriptor(
            rules.gameId(),
            "external-rules",
            BettingComponents.NO_BETTING,
            WinConditionComponents.EMPTY_HAND,
            DealComponents.UNO_RACE_DEAL,
            ActionComponents.UNO_RACE_ACTION_FLOW,
            SettlementComponents.ZERO_SUM_SCORE));
  }

  /**
   * Wires pre-built rules/table with explicit component descriptor metadata.
   */
  public GameEngine(
      GameRules rules, GameTable table, Random random, GameAssemblyDescriptor assemblyDescriptor) {
    Objects.requireNonNull(rules, "rules");
    Objects.requireNonNull(table, "table");
    Objects.requireNonNull(random, "random");
    Objects.requireNonNull(assemblyDescriptor, "assemblyDescriptor");
    this.random = random;
    this.table = table;
    this.rules = rules;
    this.gameConfig = DEFAULT_CONFIG_LOADER.load();
    this.assemblyDescriptor = assemblyDescriptor;
    this.eventPublisher = new GameEventPublisher();
  }

  /**
   * Creates an engine with a default random seed.
   *
   * @param seatOrder ordered player ids
   */
  public GameEngine(List<String> seatOrder) {
    this(seatOrder, DEFAULT_STARTING_BALANCE, new Random(), DEFAULT_CONFIG_LOADER);
  }

  /**
   * Creates an engine with a config loader.
   *
   * @param seatOrder ordered player ids
   * @param configLoader source for game config
   */
  public GameEngine(List<String> seatOrder, ConfigLoader configLoader) {
    this(seatOrder, DEFAULT_STARTING_BALANCE, new Random(), configLoader);
  }

  /**
   * Creates an engine with explicit player and random configuration.
   *
   * @param seatOrder ordered player ids
   * @param startingBalance initial chips per player
   * @param random random source used by setup/shuffle
   */
  public GameEngine(List<String> seatOrder, int startingBalance, Random random) {
    this(seatOrder, startingBalance, random, DEFAULT_CONFIG_LOADER);
  }

  /**
   * Creates an engine with explicit player/random settings and loaded game config. Currently
   * defaults to blackjack rules; future work will dispatch on {@code gameConfig.gameType()}.
   *
   * @param seatOrder ordered player ids
   * @param startingBalance initial chips per player
   * @param random random source used by setup/shuffle
   * @param configLoader source for game config
   */
  public GameEngine(
      List<String> seatOrder, int startingBalance, Random random, ConfigLoader configLoader) {
    Objects.requireNonNull(seatOrder, "seatOrder");
    this.random = Objects.requireNonNull(random, "random");
    this.gameConfig =
        Objects.requireNonNull(
            Objects.requireNonNull(configLoader, "configLoader").load(), "loaded gameConfig");
    this.table = new RulesTableState(seatOrder, startingBalance);
    AssembledGameRules assembled = createRulesForConfig(gameConfig);
    this.rules = assembled.rules();
    this.assemblyDescriptor = assembled.descriptor();
    this.eventPublisher = new GameEventPublisher();
    initializeTable();
  }

  public GameRules rules() {
    return rules;
  }

  public Random random() {
    return random;
  }

  public GameAssemblyDescriptor assemblyDescriptor() {
    return assemblyDescriptor;
  }

  /**
   * Re-runs table setup (shuffle, clear hands, phase). Same side effects as initial load for
   * externally wired engines.
   */
  public void setupTable() {
    initializeTable();
  }

  @Override
  public void addStateListener(StateListener listener) {
    stateListeners.add(Objects.requireNonNull(listener, "listener"));
  }

  @Override
  public void removeStateListener(StateListener listener) {
    stateListeners.remove(listener);
  }

  @Override
  public GameTable getState() {
    return table;
  }

  @Override
  public void updateAction(GameAction action) {
    Objects.requireNonNull(action, "action");
    publish(
        new GameEvent(
            GameEvent.Type.ACTION_RECEIVED,
            Optional.of(action.type()),
            Optional.of(action.playerId()),
            Optional.empty(),
            Optional.empty()));

    ValidationResult validationResult = rules.validateAction(action, table);
    publish(
        new GameEvent(
            GameEvent.Type.ACTION_VALIDATED,
            Optional.of(action.type()),
            Optional.of(action.playerId()),
            validationResult.message(),
            Optional.of(validationResult)));

    if (!validationResult.valid()) {
      publish(
          new GameEvent(
              GameEvent.Type.ACTION_REJECTED,
              Optional.of(action.type()),
              Optional.of(action.playerId()),
              validationResult.message(),
              Optional.of(validationResult)));
      publishAwaitingNextAction();
      return;
    }

    rules.applyAction(action, table);
    reshuffleIfShoeExhausted();
    publish(
        new GameEvent(
            GameEvent.Type.ACTION_APPLIED,
            Optional.of(action.type()),
            Optional.of(action.playerId()),
            Optional.empty(),
            Optional.empty()));
    notifyStateListeners();

    if (table.phase() == GamePhase.RESOLUTION) {
      rules.resolveRound(table);
      publish(
          new GameEvent(
              GameEvent.Type.ROUND_RESOLVED,
              Optional.of(action.type()),
              Optional.of(action.playerId()),
              Optional.of("Round resolved"),
              Optional.empty()));
      notifyStateListeners();
    }

    publishAwaitingNextAction();
  }

  @Override
  public void addEventListener(EventListener listener) {
    eventPublisher.addEventListener(listener);
  }

  @Override
  public void removeEventListener(EventListener listener) {
    eventPublisher.removeEventListener(listener);
  }

  @Override
  public void publish(GameEvent event) {
    eventPublisher.publish(event);
  }

  /**
   * After a NEW_ROUND action the shoe may be too small for another deal. Rather than letting
   * the next bet/deal cycle fail, reshuffle transparently when entering BETTING with a
   * depleted shoe. The threshold is delegated to the active {@link GameRules#minCardsForDeal}.
   */
  private void reshuffleIfShoeExhausted() {
    if (table.phase() != GamePhase.BETTING) {
      return;
    }
    int minCards = rules.minCardsForDeal(table);
    if (minCards > 0 && table.shoe().size() < minCards) {
      rules.setupTable(table, random);
    }
  }

  private void initializeTable() {
    rules.setupTable(table, random);
    notifyStateListeners();
    publish(
        new GameEvent(
            GameEvent.Type.TABLE_SETUP_COMPLETED,
            Optional.empty(),
            Optional.empty(),
            Optional.of("Table setup complete"),
            Optional.empty()));
    publishAwaitingNextAction();
  }

  private void notifyStateListeners() {
    List<StateListener> listenersSnapshot = List.copyOf(stateListeners);
    for (StateListener stateListener : listenersSnapshot) {
      stateListener.updateState(table);
    }
  }

  private void publishAwaitingNextAction() {
    publish(
        new GameEvent(
            GameEvent.Type.AWAITING_NEXT_ACTION,
            Optional.empty(),
            Optional.of(table.activePlayerId()),
            Optional.of("Waiting for next action"),
            Optional.empty()));
  }

  /**
   * Dispatches to the correct rule factory based on {@code config.gameType()}. Currently only
   * blackjack is supported; future game types will be added here or replaced with a registry.
   */
  private static AssembledGameRules createRulesForConfig(GameConfig config) {
    Objects.requireNonNull(config, "config");
    return GameRulesAssembler.assembleGame(config, new JSONLoader());
  }
}
