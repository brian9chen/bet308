package oogasalad.model.uno;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import oogasalad.model.data.Card;
import oogasalad.model.data.Deck;
import oogasalad.model.data.Hand;
import oogasalad.model.rules.ActionType;
import oogasalad.model.rules.GameAction;
import oogasalad.model.rules.GamePhase;
import oogasalad.model.rules.GameRules;
import oogasalad.model.rules.GameTable;
import oogasalad.model.rules.RoundResult;
import oogasalad.model.rules.ValidationResult;
import oogasalad.model.table.UnoRulesTableState;
import oogasalad.model.uno.action.EvaluationContext;
import oogasalad.model.uno.action.UnoAction;
import oogasalad.model.uno.action.UnoActionRuntime;
import oogasalad.model.uno.card.DrawCardEffect;
import oogasalad.model.uno.config.UNOConfig;
import oogasalad.model.uno.end.AnyPlayerHandEmptyCondition;
import oogasalad.model.uno.end.EmptyHandWinsPolicy;
import oogasalad.model.uno.end.GameEndCondition;
import oogasalad.model.uno.end.UnoTableReadView;
import oogasalad.model.uno.end.WinningPolicy;
import oogasalad.model.uno.player.DefaultPlayersManager;

/**
 * UNO rules: deal, play/draw turns, pending draw tags, empty-hand win. Uses {@link Card} with
 * suit=color, rank=face; shoe from {@link UnoDeckFactory#standardDeckCards()} when {@link
 * UNOConfig#deck()} is empty, else {@link UnoDeckFactory#cardsFromDefinitions(java.util.List)}.
 *
 * <p>Turn flow: {@link oogasalad.model.uno.flow.UnoFlowStep#CHECK_TAG_EFFECT} — if the current
 * player has a {@link DrawCardEffect} tag, only {@link ActionType#DRAW_CARD} is legal until the
 * draw is applied, then the tag clears.
 * @author Ashley Ruan
 */
public final class UnoRules implements GameRules {

  private static final int CARDS_DEALT = 7;
  private static final Set<String> UNO_WILD_COLORS = Set.of("red", "blue", "green", "yellow");

  private final String gameId;
  private final UNOConfig config;
  private final Random random;
  private final GameEndCondition gameEndCondition;
  private final WinningPolicy winningPolicy;
  private final UnoAction playCardAction;

  public UnoRules(String gameId, UNOConfig config) {
    this(gameId, config, new Random());
  }

  public UnoRules(String gameId, UNOConfig config, Random random) {
    this.gameId = Objects.requireNonNull(gameId, "gameId");
    this.config = Objects.requireNonNull(config, "config");
    this.random = Objects.requireNonNull(random, "random");
    this.gameEndCondition = new AnyPlayerHandEmptyCondition();
    this.winningPolicy = new EmptyHandWinsPolicy();
    this.playCardAction = UnoActionRuntime.resolvePlayCard(this.config);
  }

  public UNOConfig config() {
    return config;
  }

  @Override
  public String gameId() {
    return gameId;
  }

  @Override
  public void setupTable(GameTable state, Random randomSource) {
    Objects.requireNonNull(state, "state");
    Random r = randomSource != null ? randomSource : random;
    UnoRulesTableState uno = requireUno(state);
    uno.clearHandsOnly();
    clearTags(uno);
    dealFreshHand(uno, r);
  }

  /** Shuffles a new shoe, deals hands and starter discard, sets phase to {@link GamePhase#PLAYING}. */
  private void dealFreshHand(UnoRulesTableState uno, Random r) {
    List<Card> cards =
        config.deck().isEmpty()
            ? UnoDeckFactory.standardDeckCards()
            : UnoDeckFactory.cardsFromDefinitions(config.deck());
    Deck deck = new Deck(cards);
    deck.shuffle(r);
    uno.replaceShoe(deck);
    uno.dealerHand().clear();
    for (String seat : uno.turnManager().getSeatOrder()) {
      Hand h = uno.playerHand(seat);
      for (int i = 0; i < CARDS_DEALT && !uno.shoe().isEmpty(); i++) {
        uno.drawToHand(h);
      }
    }
    if (!uno.shoe().isEmpty()) {
      uno.drawToHand(uno.dealerHand());
    }
    List<String> order = uno.turnManager().getSeatOrder();
    if (!order.isEmpty()) {
      uno.turnManager().setCurrentPlayer(order.get(0));
    }
    uno.setPhase(GamePhase.PLAYING);
  }

  @Override
  public ValidationResult validateAction(GameAction action, GameTable state) {
    Objects.requireNonNull(action, "action");
    Objects.requireNonNull(state, "state");
    UnoRulesTableState uno;
    try {
      uno = requireUno(state);
    } catch (IllegalArgumentException e) {
      return ValidationResult.invalid("UNO requires UnoRulesTableState");
    }
    if (uno.phase() == GamePhase.RESOLUTION) {
      if (action.type() == ActionType.NEW_ROUND) {
        return validateNewRound(uno, action.playerId());
      }
      return ValidationResult.invalid("hand finished");
    }
    if (uno.phase() != GamePhase.PLAYING) {
      return ValidationResult.invalid("not in play phase");
    }
    if (action.type() == ActionType.NEW_ROUND) {
      return ValidationResult.invalid("NEW_ROUND only after a finished hand");
    }
    String active = uno.activePlayerId();
    if (!action.playerId().equals(active)) {
      return ValidationResult.invalid("not your turn");
    }
    int minP = config.minParticipants();
    int maxP = config.maxParticipants();
    int n = uno.turnManager().getSeatOrder().size();
    if (n < minP || n > maxP) {
      return ValidationResult.invalid("player count out of range for config");
    }
    Optional<DrawCardEffect> drawTag = pendingDrawTag(uno, active);
    return switch (action.type()) {
      case PLAY_CARD -> validatePlayCard(action, uno, drawTag);
      case DRAW_CARD -> validateDraw(drawTag);
      case CALL_UNO -> ValidationResult.ok();
      default -> ValidationResult.invalid("unsupported action for UNO: " + action.type());
    };
  }

  private static ValidationResult validateNewRound(UnoRulesTableState uno, String playerId) {
    if (!uno.turnManager().getSeatOrder().contains(playerId)) {
      return ValidationResult.invalid("unknown player");
    }
    return ValidationResult.ok();
  }

  private static ValidationResult validateDraw(@SuppressWarnings("unused") Optional<DrawCardEffect> drawTag) {
    return ValidationResult.ok();
  }

  private ValidationResult validatePlayCard(
      GameAction action, UnoRulesTableState uno, Optional<DrawCardEffect> drawTag) {
    if (drawTag.isPresent()) {
      return ValidationResult.invalid("must draw to resolve pending draw effect");
    }
    Optional<String> cid = action.cardId();
    if (cid.isEmpty() || cid.get().isBlank()) {
      return ValidationResult.invalid("PLAY_CARD requires cardId");
    }
    Hand hand = uno.playerHand(action.playerId());
    Optional<Card> cardOpt = findCardById(hand, cid.get());
    if (cardOpt.isEmpty()) {
      return ValidationResult.invalid("card not in hand");
    }
    Card played = cardOpt.get();
    ValidationResult wildColor = validateWildColorChoice(played, action);
    if (!wildColor.valid()) {
      return wildColor;
    }
    Card top = topDiscard(uno);
    EvaluationContext ctx =
        new EvaluationContext(
            UnoCardMapper.toUno(played),
            Optional.ofNullable(top).map(UnoCardMapper::toUno));
    if (!playCardAction.condition().evaluate(ctx)) {
      return ValidationResult.invalid("card does not match discard pile");
    }
    return ValidationResult.ok();
  }

  private static ValidationResult validateWildColorChoice(Card played, GameAction action) {
    boolean wild = isWildCard(played);
    Optional<String> chosen = action.wildChosenColor();
    if (wild) {
      if (chosen.isEmpty()) {
        return ValidationResult.invalid("wild card requires a chosen color");
      }
      String c = chosen.get().trim().toLowerCase(Locale.ROOT);
      if (!UNO_WILD_COLORS.contains(c)) {
        return ValidationResult.invalid("invalid wild color");
      }
      return ValidationResult.ok();
    }
    if (chosen.isPresent()) {
      return ValidationResult.invalid("chosen color only allowed for wild cards");
    }
    return ValidationResult.ok();
  }

  private static boolean isWildCard(Card played) {
    if (!played.hasAttribute(UnoCardMapper.ATTR_UNO_TYPE_ID)) {
      return false;
    }
    String tid = String.valueOf(played.getAttribute(UnoCardMapper.ATTR_UNO_TYPE_ID));
    String t = tid.toLowerCase(Locale.ROOT);
    return t.startsWith("wild_") || t.equals("wild");
  }

  @Override
  public void applyAction(GameAction action, GameTable state) {
    Objects.requireNonNull(action, "action");
    Objects.requireNonNull(state, "state");
    UnoRulesTableState uno = requireUno(state);
    switch (action.type()) {
      case NEW_ROUND -> applyNewRound(uno);
      case DRAW_CARD -> applyDraw(uno, action.playerId());
      case PLAY_CARD -> applyPlayCard(uno, action);
      case CALL_UNO -> { /* no-op for model */ }
      default -> throw new IllegalStateException("unexpected action: " + action.type());
    }
    maybeSettleGame(uno);
  }

  private void applyNewRound(UnoRulesTableState uno) {
    uno.clearHandsForNewRound();
    clearTags(uno);
    dealFreshHand(uno, random);
  }

  private void applyDraw(UnoRulesTableState uno, String playerId) {
    Optional<DrawCardEffect> tag = pendingDrawTag(uno, playerId);
    int times = tag.map(DrawCardEffect::count).orElse(1);
    Hand h = uno.playerHand(playerId);
    for (int i = 0; i < times; i++) {
      drawOne(uno, h);
    }
    if (tag.isPresent()) {
      uno.playersManager().clearTag(playerId);
    }
    uno.turnManager().advanceClockwise(1);
  }

  private void applyPlayCard(UnoRulesTableState uno, GameAction action) {
    playCardAction.effect().execute(uno, action);
  }

  private void maybeSettleGame(UnoRulesTableState uno) {
    UnoTableReadView view = new UnoTableReadView(uno);
    if (!gameEndCondition.isGameOver(view)) {
      return;
    }
    uno.setPhase(GamePhase.RESOLUTION);
    Optional<String> winner = winningPolicy.winner(view);
    for (String pid : uno.turnManager().getSeatOrder()) {
      if (winner.isPresent() && winner.get().equals(pid)) {
        uno.setRoundResult(pid, new RoundResult(RoundResult.UNO_WIN, 0));
      } else {
        uno.setRoundResult(pid, new RoundResult(RoundResult.LOSE, 0));
      }
    }
  }

  @Override
  public void resolveRound(GameTable state) {
    Objects.requireNonNull(state, "state");
    // Single-hand UNO: outcomes already set when entering RESOLUTION.
  }

  @Override
  public List<ActionType> availableActions(String playerId, GameTable state) {
    try {
      UnoRulesTableState uno = requireUno(state);
      if (uno.phase() == GamePhase.RESOLUTION) {
        if (uno.turnManager().getSeatOrder().contains(playerId)) {
          return List.of(ActionType.NEW_ROUND);
        }
        return List.of();
      }
      if (uno.phase() != GamePhase.PLAYING) {
        return List.of();
      }
      if (!playerId.equals(uno.activePlayerId())) {
        return List.of();
      }
      UnoTableReadView view = new UnoTableReadView(uno);
      if (gameEndCondition.isGameOver(view)) {
        return List.of();
      }
      if (pendingDrawTag(uno, playerId).isPresent()) {
        return List.of(ActionType.DRAW_CARD);
      }
      return List.of(ActionType.PLAY_CARD, ActionType.DRAW_CARD, ActionType.CALL_UNO);
    } catch (IllegalArgumentException e) {
      return List.of();
    }
  }

  private void drawOne(UnoRulesTableState uno, Hand into) {
    if (!uno.shoe().isEmpty()) {
      uno.drawToHand(into);
      return;
    }
    reshuffleDiscardIntoShoe(uno);
    uno.drawToHand(into);
  }

  private void reshuffleDiscardIntoShoe(UnoRulesTableState uno) {
    Hand dis = uno.dealerHand();
    if (dis.size() <= 1) {
      throw new IllegalStateException("cannot draw: shoe empty and nothing to reshuffle");
    }
    Card top = dis.removeCardAt(dis.size() - 1);
    List<Card> under = new ArrayList<>(dis.asUnmodifiableList());
    dis.clear();
    dis.addCard(top);
    Deck rebuilt = new Deck(under);
    rebuilt.shuffle(random);
    uno.replaceShoe(rebuilt);
  }

  private static Optional<DrawCardEffect> pendingDrawTag(UnoRulesTableState uno, String playerId) {
    return uno.playersManager()
        .pendingTagFor(playerId)
        .filter(DrawCardEffect.class::isInstance)
        .map(DrawCardEffect.class::cast);
  }

  private static Optional<Card> findCardById(Hand hand, String cardId) {
    for (Card c : hand) {
      if (c.getId().equals(cardId)) {
        return Optional.of(c);
      }
    }
    return Optional.empty();
  }

  private static Card topDiscard(UnoRulesTableState uno) {
    Hand d = uno.dealerHand();
    if (d.isEmpty()) {
      return null;
    }
    return d.getCard(d.size() - 1);
  }

  private static UnoRulesTableState requireUno(GameTable state) {
    if (state instanceof UnoRulesTableState u) {
      return u;
    }
    throw new IllegalArgumentException("expected UnoRulesTableState");
  }

  private static void clearTags(UnoRulesTableState uno) {
    if (uno.playersManager() instanceof DefaultPlayersManager d) {
      d.clearAllTags();
    }
  }
}
