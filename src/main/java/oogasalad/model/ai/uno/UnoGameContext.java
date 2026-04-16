package oogasalad.model.ai.uno;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import oogasalad.model.ai.GameContext;
import oogasalad.model.authoring.CardTemplate;
import oogasalad.model.runtime.CardInstance;
import oogasalad.model.runtime.GameState;
import oogasalad.model.runtime.PlayerState;

/**
 * Immutable snapshot of UNO game state for AI decision-making. Captures the AI player's hand,
 * the top discard card, the current active color, play direction, draw pile size, and each
 * opponent's hand size (without revealing their cards).
 *
 * <p>Also pre-computes which cards in the AI's hand are legally playable given the current
 * discard and active color, exposed via {@link #playableCards()}.
 *
 * @author Brian Chen
 */
public class UnoGameContext implements GameContext {

  /**
   * A card in the AI's hand that can be legally played.
   *
   * @param instanceId the runtime card instance id (needed for the {@code move} action)
   * @param cardTypeId the card template type id
   * @param suit card suit/color (e.g. "Red", "Wild")
   * @param rank card rank (e.g. "7", "Skip", "WildDrawFour")
   */
  public record PlayableCard(String instanceId, String cardTypeId, String suit, String rank) {}

  /**
   * A card descriptor for prompt display (no instance id exposed to prompt text).
   *
   * @param instanceId runtime id for action data
   * @param displayName human-readable card name (e.g. "Red 7", "Wild")
   * @param suit the card's suit
   * @param rank the card's rank
   */
  public record HandCard(String instanceId, String displayName, String suit, String rank) {}

  private final String activePlayerId;
  private final String currentPhase;
  private final List<String> allPlayerIds;
  private final Map<String, Integer> playerBalances;
  private final List<HandCard> hand;
  private final List<PlayableCard> playableCards;
  private final String topDiscardSuit;
  private final String topDiscardRank;
  private final String topDiscardDisplay;
  private final String currentColor;
  private final int direction;
  private final int drawPileSize;
  private final Map<String, Integer> opponentHandSizes;
  private final Set<String> humanPlayerIds;

  private UnoGameContext(Builder builder) {
    this.activePlayerId = builder.activePlayerId;
    this.currentPhase = builder.currentPhase;
    this.allPlayerIds = List.copyOf(builder.allPlayerIds);
    this.playerBalances = Collections.unmodifiableMap(new LinkedHashMap<>(builder.playerBalances));
    this.hand = List.copyOf(builder.hand);
    this.playableCards = List.copyOf(builder.playableCards);
    this.topDiscardSuit = builder.topDiscardSuit;
    this.topDiscardRank = builder.topDiscardRank;
    this.topDiscardDisplay = builder.topDiscardDisplay;
    this.currentColor = builder.currentColor;
    this.direction = builder.direction;
    this.drawPileSize = builder.drawPileSize;
    this.opponentHandSizes = Collections.unmodifiableMap(
        new LinkedHashMap<>(builder.opponentHandSizes));
    this.humanPlayerIds = Set.copyOf(builder.humanPlayerIds);
  }

  /**
   * Snapshots the current UNO game state from the data-driven runtime {@link GameState}.
   *
   * @param gameState the live game state
   * @param aiSeatId  the AI player whose perspective this context represents
   * @return an immutable context snapshot
   */
  public static UnoGameContext fromGameState(GameState gameState, String aiSeatId) {
    Objects.requireNonNull(gameState, "gameState");
    Objects.requireNonNull(aiSeatId, "aiSeatId");

    String currentColor = resolveString(gameState.getVariable("currentColor"), "");
    int direction = resolveInt(gameState.getVariable("direction"), 1);

    Builder b = new Builder()
        .activePlayerId(aiSeatId)
        .currentPhase(gameState.currentPhase() != null ? gameState.currentPhase() : "")
        .allPlayerIds(new ArrayList<>(gameState.turnOrder()))
        .currentColor(currentColor)
        .direction(direction);

    for (PlayerState ps : gameState.players().values()) {
      b.playerBalance(ps.playerId(), ps.score());
    }

    String topSuit = "";
    String topRank = "";
    String topDisplay = "(empty)";
    if (gameState.hasZone("discardPile") && !gameState.zone("discardPile").isEmpty()) {
      CardInstance topCard = gameState.zone("discardPile").peekTop();
      CardTemplate t = gameState.getCardTemplate(topCard.cardTypeId());
      if (t != null) {
        topSuit = t.suit();
        topRank = t.rank();
        topDisplay = formatCardName(t.suit(), t.rank());
      }
    }
    b.topDiscard(topSuit, topRank, topDisplay);

    if (gameState.hasZone("drawPile")) {
      b.drawPileSize(gameState.zone("drawPile").size());
    }

    String handZone = "hand_" + aiSeatId;
    List<HandCard> handCards = new ArrayList<>();
    List<PlayableCard> playable = new ArrayList<>();
    if (gameState.hasZone(handZone)) {
      for (CardInstance ci : gameState.zone(handZone).cards()) {
        CardTemplate t = gameState.getCardTemplate(ci.cardTypeId());
        if (t == null) {
          continue;
        }
        String suit = t.suit();
        String rank = t.rank();
        handCards.add(new HandCard(ci.instanceId(), formatCardName(suit, rank), suit, rank));
        if (isPlayable(suit, rank, currentColor, topSuit, topRank)) {
          playable.add(new PlayableCard(ci.instanceId(), ci.cardTypeId(), suit, rank));
        }
      }
    }
    b.hand(handCards).playableCards(playable);

    Map<String, Integer> oppSizes = new LinkedHashMap<>();
    for (String pid : gameState.turnOrder()) {
      if (!pid.equals(aiSeatId)) {
        String oppZone = "hand_" + pid;
        int size = gameState.hasZone(oppZone) ? gameState.zone(oppZone).size() : 0;
        oppSizes.put(pid, size);
      }
    }
    b.opponentHandSizes(oppSizes);

    Set<String> humanIds = gameState.players().values().stream()
        .filter(ps -> !isAutomatedSeatType(ps.type()))
        .map(PlayerState::playerId)
        .collect(Collectors.toCollection(HashSet::new));
    b.humanPlayerIds(humanIds);

    return b.build();
  }

  private static boolean isPlayable(
      String cardSuit, String cardRank, String activeColor,
      String discardSuit, String discardRank) {
    if ("Wild".equalsIgnoreCase(cardSuit)) {
      return true;
    }
    if (activeColor != null && activeColor.equalsIgnoreCase(cardSuit)) {
      return true;
    }
    return discardRank != null && discardRank.equalsIgnoreCase(cardRank);
  }

  private static boolean isAutomatedSeatType(String type) {
    return "ai".equals(type) || "llm".equals(type);
  }

  private static String formatCardName(String suit, String rank) {
    if ("Wild".equalsIgnoreCase(suit)) {
      return rank;
    }
    return suit + " " + rank;
  }

  private static int resolveInt(Object value, int fallback) {
    if (value instanceof Number n) {
      return n.intValue();
    }
    if (value instanceof String s) {
      try {
        return (int) Double.parseDouble(s);
      } catch (NumberFormatException e) {
        return fallback;
      }
    }
    return fallback;
  }

  private static String resolveString(Object value, String fallback) {
    if (value instanceof String s) {
      return s;
    }
    return value != null ? value.toString() : fallback;
  }

  // ── GameContext interface ──────────────────────────────────────────────────

  @Override
  public String gameType() {
    return "uno";
  }

  @Override
  public String activePlayerId() {
    return activePlayerId;
  }

  @Override
  public String currentPhase() {
    return currentPhase;
  }

  @Override
  public List<String> allPlayerIds() {
    return allPlayerIds;
  }

  @Override
  public Map<String, Integer> playerBalances() {
    return playerBalances;
  }

  @Override
  public String actionHistoryActorLabel(String playerId) {
    if (playerId == null) {
      return "Unknown";
    }
    if (humanPlayerIds.contains(playerId) || "You".equalsIgnoreCase(playerId.trim())) {
      return "Human player";
    }
    return playerId;
  }

  @Override
  public String toPromptFragment() {
    StringBuilder sb = new StringBuilder();
    sb.append("Game: UNO\n");
    sb.append("Phase: ").append(currentPhase).append("\n");
    sb.append("Current active color: ").append(currentColor).append("\n");
    sb.append("Top discard card: ").append(topDiscardDisplay).append("\n");
    sb.append("Play direction: ").append(direction == 1 ? "clockwise" : "counter-clockwise")
        .append("\n");
    sb.append("Draw pile: ").append(drawPileSize).append(" cards remaining\n\n");

    sb.append("Your seat: ").append(activePlayerId).append("\n");
    sb.append("Your hand (").append(hand.size()).append(" cards):\n");
    for (HandCard c : hand) {
      sb.append("  - ").append(c.displayName()).append(" [").append(c.instanceId()).append("]");
      if (playableCards.stream().anyMatch(p -> p.instanceId().equals(c.instanceId()))) {
        sb.append(" (PLAYABLE)");
      }
      sb.append("\n");
    }

    sb.append("\nOpponents:\n");
    for (Map.Entry<String, Integer> entry : opponentHandSizes.entrySet()) {
      sb.append("  ").append(actionHistoryActorLabel(entry.getKey()));
      sb.append(": ").append(entry.getValue()).append(" cards");
      if (entry.getValue() == 1) {
        sb.append(" — UNO!");
      }
      sb.append("\n");
    }
    return sb.toString();
  }

  // ── UNO-specific accessors ────────────────────────────────────────────────

  public List<HandCard> hand() {
    return hand;
  }

  public List<PlayableCard> playableCards() {
    return playableCards;
  }

  public String topDiscardSuit() {
    return topDiscardSuit;
  }

  public String topDiscardRank() {
    return topDiscardRank;
  }

  public String topDiscardDisplay() {
    return topDiscardDisplay;
  }

  public String currentColor() {
    return currentColor;
  }

  public int direction() {
    return direction;
  }

  public int drawPileSize() {
    return drawPileSize;
  }

  public Map<String, Integer> opponentHandSizes() {
    return opponentHandSizes;
  }

  // ── Builder ───────────────────────────────────────────────────────────────

  public static class Builder {

    private String activePlayerId;
    private String currentPhase = "";
    private List<String> allPlayerIds = List.of();
    private final Map<String, Integer> playerBalances = new LinkedHashMap<>();
    private List<HandCard> hand = List.of();
    private List<PlayableCard> playableCards = List.of();
    private String topDiscardSuit = "";
    private String topDiscardRank = "";
    private String topDiscardDisplay = "";
    private String currentColor = "";
    private int direction = 1;
    private int drawPileSize;
    private Map<String, Integer> opponentHandSizes = new LinkedHashMap<>();
    private Set<String> humanPlayerIds = Set.of();

    public Builder activePlayerId(String val) { activePlayerId = val; return this; }
    public Builder currentPhase(String val) { currentPhase = val; return this; }
    public Builder allPlayerIds(List<String> val) { allPlayerIds = val; return this; }
    public Builder playerBalance(String pid, int val) { playerBalances.put(pid, val); return this; }
    public Builder hand(List<HandCard> val) { hand = val; return this; }
    public Builder playableCards(List<PlayableCard> val) { playableCards = val; return this; }
    public Builder currentColor(String val) { currentColor = val; return this; }
    public Builder direction(int val) { direction = val; return this; }
    public Builder drawPileSize(int val) { drawPileSize = val; return this; }
    public Builder opponentHandSizes(Map<String, Integer> val) {
      opponentHandSizes = val;
      return this;
    }
    public Builder humanPlayerIds(Set<String> val) {
      humanPlayerIds = val != null ? val : Set.of();
      return this;
    }

    public Builder topDiscard(String suit, String rank, String display) {
      this.topDiscardSuit = suit;
      this.topDiscardRank = rank;
      this.topDiscardDisplay = display;
      return this;
    }

    public UnoGameContext build() {
      Objects.requireNonNull(activePlayerId, "activePlayerId");
      return new UnoGameContext(this);
    }
  }
}
