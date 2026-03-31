package oogasalad.model.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import oogasalad.model.data.Card;
import oogasalad.model.data.Deck;
import oogasalad.model.engine.GameEngine;
import oogasalad.model.rules.GameRules;
import oogasalad.model.rules.blackjack.BlackjackRuleFactory;
import oogasalad.model.rules.blackjack.BlackjackRules;
import oogasalad.model.rules.blackjack.HandTotalRules;
import oogasalad.model.rules.dealing.RoundRobinInitialDeal;
import oogasalad.model.table.RulesTableState;
import oogasalad.util.JSONLoader;

/**
 * Builds a GameEngine from a config path.
 *
 * @author Ashley Ruan
 */
public class GameFactory {

  private final JSONLoader loader;

  public GameFactory() {
    this(new JSONLoader());
  }

  public GameFactory(JSONLoader loader) {
    this.loader = Objects.requireNonNull(loader, "loader");
  }

  /**
   * Builds a configured blackjack engine by reading the given game config JSON and its referenced
   * deck JSON.
   *
   * @param blackjackConfigPath path like {@code data/games/blackjack.json}
   * @param seatOrder player ids in turn order (dealer not included)
   * @param startingBalance starting chips per player
   */
  public GameEngine createBlackjackEngine(String blackjackConfigPath, List<String> seatOrder, int startingBalance) {
    Objects.requireNonNull(blackjackConfigPath, "blackjackConfigPath");
    Objects.requireNonNull(seatOrder, "seatOrder");

    GameConfig gameConfig = loader.load(blackjackConfigPath, GameConfig.class);
    if (gameConfig == null || gameConfig.blackjack() == null) {
      throw new IllegalArgumentException("Invalid blackjack config: missing 'blackjack' section");
    }
    GameConfig.Blackjack bj = gameConfig.blackjack();

    CardConfig cardConfig = loader.load(bj.deckSource(), CardConfig.class);
    Deck shoe = buildShoe(cardConfig, bj.numberOfDecks());

    BlackjackRuleConfig ruleConfig = buildBlackjackRuleConfig(gameConfig, bj, shoe);
    BlackjackRules rules = BlackjackRuleFactory.create(ruleConfig);

    RulesTableState table = new RulesTableState(seatOrder, startingBalance);

    // Ensure the shoe created from JSON is the one used.
    // Rules.setupTable will call DeckFactory.createDeck() and replaceShoe(...).
    // Our DeckFactory below returns a fresh copy each setup call, so the engine can reset cleanly.
    GameEngine engine = new GameEngine((GameRules) rules, table, new Random());
    engine.setupTable();
    return engine;
  }

  private BlackjackRuleConfig buildBlackjackRuleConfig(GameConfig root, GameConfig.Blackjack bj, Deck baseShoe) {
    String gameId = (root.gameId() != null && !root.gameId().isBlank()) ? root.gameId() : "blackjack";

    HandTotalRules handTotalRules = HandTotalRules.fromRankMap(
        Objects.requireNonNull(bj.rankValues(), "rankValues"));

    // Build a fresh shoe each time setupTable() is called.
    CardConfig cardConfig = loader.load(bj.deckSource(), CardConfig.class);
    var deckFactory = (oogasalad.model.rules.blackjack.DeckFactory) () -> buildShoe(cardConfig, bj.numberOfDecks());

    var shuffleStrategy = (oogasalad.model.rules.blackjack.ShuffleStrategy) (deck, random) -> deck.shuffle(random);

    var initialDealStrategy = new RoundRobinInitialDeal(bj.initialDealPasses());

    var dealerDrawPolicy = (oogasalad.model.rules.blackjack.DealerDrawPolicy) (dealerHand, evaluator) -> {
      int total = evaluator.bestTotal(dealerHand);
      boolean soft = evaluator.isSoft(dealerHand);
      String standsOn = Objects.requireNonNullElse(bj.dealerStandsOn(), "HARD17").toUpperCase(Locale.ROOT);
      boolean standOnSoft17 = standsOn.equals("SOFT17") || standsOn.equals("S17") || standsOn.equals("STAND_ON_SOFT_17");
      if (total < 17) return true;
      if (total > 17) return false;
      // total == 17
      if (!soft) return false;            // hard 17 stands
      return !standOnSoft17;              // soft 17 hits only when configured to hit soft 17
    };

    var payoutPolicy = (oogasalad.model.rules.blackjack.BlackjackPayoutPolicy) ctx -> {
      int bet = ctx.betChips();
      if (bet <= 0) return 0;

      if (ctx.playerBust()) return 0;
      if (ctx.dealerNatural()) {
        return ctx.playerNatural() ? bet : 0;
      }
      if (ctx.playerNatural()) {
        double mult = ratioToDouble(bj.payoutRatios().blackjack());
        return bet + (int) Math.round(bet * mult);
      }

      boolean dealerBust = ctx.dealerTotal() > ctx.bustThreshold();
      if (dealerBust) {
        double mult = ratioToDouble(bj.payoutRatios().win());
        return bet + (int) Math.round(bet * mult);
      }

      if (ctx.playerTotal() > ctx.dealerTotal()) {
        double mult = ratioToDouble(bj.payoutRatios().win());
        return bet + (int) Math.round(bet * mult);
      }
      if (ctx.playerTotal() == ctx.dealerTotal()) {
        return bet; // push
      }
      return 0;
    };

    return new BlackjackRuleConfig(
        gameId,
        bj.tableMinBet(),
        bj.tableMaxBet(),
        handTotalRules,
        deckFactory,
        shuffleStrategy,
        initialDealStrategy,
        dealerDrawPolicy,
        payoutPolicy,
        bj.bustThreshold(),
        bj.naturalHandCardCount(),
        bj.doubleDownHandSize(),
        bj.doubleDownStakeMultiplier());
  }

  private static double ratioToDouble(GameConfig.Ratio r) {
    if (r == null) return 1.0;
    if (r.denominator() == 0) throw new IllegalArgumentException("payout ratio denominator cannot be 0");
    return ((double) r.numerator()) / r.denominator();
  }

  private static Deck buildShoe(CardConfig cardConfig, int numberOfDecks) {
    Objects.requireNonNull(cardConfig, "cardConfig");
    if (numberOfDecks < 1) {
      throw new IllegalArgumentException("numberOfDecks must be >= 1");
    }
    List<Card> oneDeck = new ArrayList<>();
    if (cardConfig.cards() != null) {
      for (CardConfig.CardDefinition def : cardConfig.cards()) {
        if (def == null) continue;
        String suit = def.suit();
        String rank = def.rank();
        if (suit == null || rank == null) {
          throw new IllegalArgumentException("Card definition missing suit/rank");
        }
        String id = (def.id() != null && !def.id().isBlank())
            ? def.id()
            : (normalize(suit) + "_" + normalize(rank));
        Map<String, Object> attrs = def.attributes();
        oneDeck.add(new Card(id, suit, rank, attrs));
      }
    }
    if (oneDeck.isEmpty()) {
      throw new IllegalArgumentException("Card config contains no cards");
    }
    List<Card> shoeCards = new ArrayList<>(oneDeck.size() * numberOfDecks);
    for (int i = 0; i < numberOfDecks; i++) {
      shoeCards.addAll(oneDeck);
    }
    return new Deck(shoeCards);
  }

  private static String normalize(String s) {
    return s.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", "");
  }
}
