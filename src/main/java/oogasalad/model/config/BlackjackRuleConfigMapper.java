package oogasalad.model.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import oogasalad.model.data.Card;
import oogasalad.model.data.Deck;
import oogasalad.model.rules.blackjack.HandTotalRules;
import oogasalad.model.rules.dealing.RoundRobinInitialDeal;
import oogasalad.util.JSONLoader;

/**
 * Maps loaded game JSON (with a {@code blackjack} section) and deck JSON into {@link
 * BlackjackRuleConfig}. Keeps policy wiring in one place so {@link GameFactory} and {@link
 * oogasalad.model.engine.GameEngine} stay thin.
 *
 * @author Larry
 */
public final class BlackjackRuleConfigMapper {

  private BlackjackRuleConfigMapper() {}

  /**
   * @param root loaded game config (must have non-null {@code blackjack})
   * @param loader used to load {@link CardConfig} from {@code blackjack.deckSource()}
   */
  public static BlackjackRuleConfig fromGameConfig(GameConfig root, JSONLoader loader) {
    Objects.requireNonNull(root, "root");
    Objects.requireNonNull(loader, "loader");
    if (root.blackjack() == null) {
      throw new IllegalArgumentException("Game config must include a 'blackjack' section");
    }
    GameConfig.Blackjack bj = root.blackjack();

    CardConfig cardConfig = loader.load(bj.deckSource(), CardConfig.class);

    HandTotalRules handTotalRules =
        HandTotalRules.fromRankMap(Objects.requireNonNull(bj.rankValues(), "rankValues"));

    var deckFactory =
        (oogasalad.model.rules.blackjack.DeckFactory) () -> buildShoe(cardConfig, bj.numberOfDecks());

    var shuffleStrategy =
        (oogasalad.model.rules.blackjack.ShuffleStrategy) (deck, random) -> deck.shuffle(random);

    var initialDealStrategy = new RoundRobinInitialDeal(bj.initialDealPasses());

    var dealerDrawPolicy =
        (oogasalad.model.rules.blackjack.DealerDrawPolicy)
            (dealerHand, evaluator) -> {
              int total = evaluator.bestTotal(dealerHand);
              boolean soft = evaluator.isSoft(dealerHand);
              String standsOn =
                  Objects.requireNonNullElse(bj.dealerStandsOn(), "HARD17").toUpperCase(Locale.ROOT);
              boolean standOnSoft17 =
                  standsOn.equals("SOFT17")
                      || standsOn.equals("S17")
                      || standsOn.equals("STAND_ON_SOFT_17");
              if (total < 17) {
                return true;
              }
              if (total > 17) {
                return false;
              }
              if (!soft) {
                return false;
              }
              return !standOnSoft17;
            };

    var payoutPolicy =
        (oogasalad.model.rules.blackjack.BlackjackPayoutPolicy)
            ctx -> {
              int bet = ctx.betChips();
              if (bet <= 0) {
                return 0;
              }

              if (ctx.playerBust()) {
                return 0;
              }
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
                return bet;
              }
              return 0;
            };

    String gameId =
        (root.gameId() != null && !root.gameId().isBlank()) ? root.gameId() : "blackjack";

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

  static double ratioToDouble(GameConfig.Ratio r) {
    if (r == null) {
      return 1.0;
    }
    if (r.denominator() == 0) {
      throw new IllegalArgumentException("payout ratio denominator cannot be 0");
    }
    return ((double) r.numerator()) / r.denominator();
  }

  static Deck buildShoe(CardConfig cardConfig, int numberOfDecks) {
    Objects.requireNonNull(cardConfig, "cardConfig");
    if (numberOfDecks < 1) {
      throw new IllegalArgumentException("numberOfDecks must be >= 1");
    }
    List<Card> oneDeck = new ArrayList<>();
    if (cardConfig.cards() != null) {
      for (CardConfig.CardDefinition def : cardConfig.cards()) {
        if (def == null) {
          continue;
        }
        String suit = def.suit();
        String rank = def.rank();
        if (suit == null || rank == null) {
          throw new IllegalArgumentException("Card definition missing suit/rank");
        }
        String id =
            (def.id() != null && !def.id().isBlank())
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
