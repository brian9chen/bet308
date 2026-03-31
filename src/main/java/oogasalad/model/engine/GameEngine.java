package oogasalad.model.engine;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import oogasalad.model.config.BlackjackRuleConfig;
import oogasalad.model.config.GameConfig;
import oogasalad.model.data.Card;
import oogasalad.model.data.Deck;
import oogasalad.model.rules.GameAction;
import oogasalad.model.rules.GamePhase;
import oogasalad.model.rules.GameRules;
import oogasalad.model.rules.GameTable;
import oogasalad.model.rules.ValidationResult;
import oogasalad.model.rules.blackjack.BlackjackPayoutPolicy;
import oogasalad.model.rules.blackjack.BlackjackRuleFactory;
import oogasalad.model.rules.blackjack.BlackjackRules;
import oogasalad.model.rules.blackjack.HandTotalRules;
import oogasalad.model.rules.dealing.RoundRobinInitialDeal;
import oogasalad.model.table.RulesTableState;
import oogasalad.util.ConfigLoader;

/**
 * State machine driver.
 *
 * @author Carrie Hang
 * @author Ashley Ruan
 */
public class GameEngine implements StatePublisher, EventPublisher {

  /** Used when no JSON/config is supplied; {@link #createBlackjackRules} still uses hardcoded rules. */
  private static final ConfigLoader DEFAULT_CONFIG_LOADER =
      () -> new GameConfig("blackjack", "blackjack", null);

  private static final int DEFAULT_STARTING_BALANCE = 1000;
  private static final int DEFAULT_MIN_BET = 10;
  private static final int DEFAULT_MAX_BET = 500;
  private static final int DEFAULT_BUST_THRESHOLD = 21;
  private static final int DEFAULT_NATURAL_CARD_COUNT = 2;
  private static final int DEFAULT_DOUBLE_DOWN_HAND_SIZE = 2;
  private static final int DEFAULT_DOUBLE_DOWN_STAKE_MULTIPLIER = 2;

  private final List<StateListener> stateListeners = new ArrayList<>();
  private final GameEventPublisher eventPublisher;
  private final GameTable table;
  private final GameRules rules;
  private final Random random;
  private final GameConfig gameConfig;

  /**
   * Wires pre-built rules and table (e.g. from {@link oogasalad.model.config.GameFactory}). Uses a
   * placeholder {@link GameConfig} reference only to satisfy the {@code final} field; rules are not
   * re-derived from config.
   */
  public GameEngine(GameRules rules, GameTable table, Random random) {
    Objects.requireNonNull(rules, "rules");
    Objects.requireNonNull(table, "table");
    Objects.requireNonNull(random, "random");
    this.random = random;
    this.table = table;
    this.rules = rules;
    this.gameConfig = DEFAULT_CONFIG_LOADER.load();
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
   * Creates an engine with explicit player/random settings and loaded game config.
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
    this.rules = createBlackjackRules(gameConfig);
    this.eventPublisher = new GameEventPublisher();
    initializeTable();
  }

  public GameRules rules() {
    return rules;
  }

  public Random random() {
    return random;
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
   * Placeholder rules builder.
   *
   * <p>After {@link oogasalad.model.config.GameConfig} and {@link
   * oogasalad.model.config.BlackjackRuleConfig} are fully defined/mapped, construct config from the
   * loaded game config and instantiate rules through {@link
   * oogasalad.model.rules.blackjack.BlackjackRuleFactory#create(BlackjackRuleConfig)}.
   */
  private BlackjackRules createBlackjackRules(GameConfig config) {
    Objects.requireNonNull(config, "config");
    HandTotalRules handTotalRules =
        HandTotalRules.builder().put("A", 1, 11).put("J", 10).put("Q", 10).put("K", 10).build();

    BlackjackRuleConfig blackjackConfig =
        new BlackjackRuleConfig(
            "blackjack",
            DEFAULT_MIN_BET,
            DEFAULT_MAX_BET,
            handTotalRules,
            this::createStandardDeck,
            Deck::shuffle,
            new RoundRobinInitialDeal(2),
            (dealerHand, evaluator) -> evaluator.bestTotal(dealerHand) < 17,
            this::defaultPayoutCredit,
            DEFAULT_BUST_THRESHOLD,
            DEFAULT_NATURAL_CARD_COUNT,
            DEFAULT_DOUBLE_DOWN_HAND_SIZE,
            DEFAULT_DOUBLE_DOWN_STAKE_MULTIPLIER);
    return BlackjackRuleFactory.create(blackjackConfig);
  }

  /**
   * Placeholder deck factory.
   *
   * <p>This temporary implementation should be replaced by the canonical deck construction path
   * provided by the data layer (see {@link oogasalad.model.data.Deck}).
   */
  private Deck createStandardDeck() {
    Deck deck = new Deck();
    String[] suits = {"Hearts", "Diamonds", "Clubs", "Spades"};
    String[] ranks = {"A", "2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K"};
    for (String suit : suits) {
      for (String rank : ranks) {
        String id = suit.toLowerCase() + "_" + rank;
        deck.addToTop(new Card(id, suit, rank, null));
      }
    }
    return deck;
  }

  /**
   * Placeholder payout policy.
   *
   * <p>After config schemas are finalized, payout behavior should come from loaded configuration and
   * be wired via {@link oogasalad.model.rules.blackjack.BlackjackRuleFactory#create(BlackjackRuleConfig)}.
   *
   * <p>The actual payout/settlement logic should be implemented by the betting API.
   */
  private int defaultPayoutCredit(BlackjackPayoutPolicy.SettlementContext context) {
    int bet = context.betChips();
    if (context.playerBust()) {
      return 0;
    }
    if (context.playerNatural() && !context.dealerNatural()) {
      return bet * 5 / 2;
    }
    boolean dealerBust = context.dealerTotal() > context.bustThreshold();
    if (dealerBust || context.playerTotal() > context.dealerTotal()) {
      return bet * 2;
    }
    if (context.playerTotal() == context.dealerTotal()) {
      return bet;
    }
    return 0;
  }
}
