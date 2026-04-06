package oogasalad.model.ai.poker;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import oogasalad.model.ai.GameContext;
import oogasalad.model.data.Card;
import oogasalad.model.rules.GameTable;
import oogasalad.model.rules.poker.PokerRules;

/**
 * Immutable snapshot of poker game state for AI decision-making. Captures everything
 * an AI player would see at a real table: their own hole cards, community cards,
 * pot, stacks, positions, blinds, and who has folded.
 *
 * @author Brian Chen
 */
public class PokerGameContext implements GameContext {

  private final String activePlayerId;
  private final String currentPhase;
  private final List<String> allPlayerIds;
  private final Map<String, Integer> balances;
  private final Map<String, Integer> currentBets;
  private final Set<String> foldedPlayers;
  private final List<String> holeCards;
  private final List<String> communityCards;
  private final int pot;
  private final int currentBetToMatch;
  private final int smallBlind;
  private final int bigBlind;
  private final int dealerButtonIndex;

  private PokerGameContext(Builder builder) {
    this.activePlayerId = builder.activePlayerId;
    this.currentPhase = builder.currentPhase;
    this.allPlayerIds = List.copyOf(builder.allPlayerIds);
    this.balances = Collections.unmodifiableMap(new LinkedHashMap<>(builder.balances));
    this.currentBets = Collections.unmodifiableMap(new LinkedHashMap<>(builder.currentBets));
    this.foldedPlayers = Set.copyOf(builder.foldedPlayers);
    this.holeCards = List.copyOf(builder.holeCards);
    this.communityCards = List.copyOf(builder.communityCards);
    this.pot = builder.pot;
    this.currentBetToMatch = builder.currentBetToMatch;
    this.smallBlind = builder.smallBlind;
    this.bigBlind = builder.bigBlind;
    this.dealerButtonIndex = builder.dealerButtonIndex;
  }

  /**
   * Snapshots the current poker game state from the live table and rules objects.
   *
   * @param table     the mutable game table
   * @param rules     the poker rules (for blind amounts and bet-to-match)
   * @param aiSeatId  the AI player whose perspective this context represents
   * @return an immutable context snapshot
   */
  public static PokerGameContext fromTableState(GameTable table, PokerRules rules, String aiSeatId) {
    Objects.requireNonNull(table, "table");
    Objects.requireNonNull(rules, "rules");
    Objects.requireNonNull(aiSeatId, "aiSeatId");

    Builder b = new Builder()
        .activePlayerId(aiSeatId)
        .currentPhase(table.phase().name())
        .allPlayerIds(table.seatOrder())
        .pot(table.pot())
        .currentBetToMatch(rules.currentBetToMatch())
        .smallBlind(rules.smallBlind())
        .bigBlind(rules.bigBlind())
        .dealerButtonIndex(rules.dealerButtonIndex());

    for (String seat : table.seatOrder()) {
      b.balance(seat, table.balance(seat));
      b.currentBet(seat, table.bet(seat));
    }

    b.foldedPlayers(table.inactivePlayersView());

    b.holeCards(
        table.playerHand(aiSeatId).asUnmodifiableList().stream()
            .map(Card::toString)
            .collect(Collectors.toList()));

    b.communityCards(
        table.dealerHand().asUnmodifiableList().stream()
            .map(Card::toString)
            .collect(Collectors.toList()));

    return b.build();
  }

  @Override
  public String gameType() {
    return "poker";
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
    return balances;
  }

  public Map<String, Integer> currentBets() {
    return currentBets;
  }

  public Set<String> foldedPlayers() {
    return foldedPlayers;
  }

  public List<String> holeCards() {
    return holeCards;
  }

  public List<String> communityCards() {
    return communityCards;
  }

  public int pot() {
    return pot;
  }

  public int currentBetToMatch() {
    return currentBetToMatch;
  }

  public int smallBlind() {
    return smallBlind;
  }

  public int bigBlind() {
    return bigBlind;
  }

  public int dealerButtonIndex() {
    return dealerButtonIndex;
  }

  @Override
  public String toPromptFragment() {
    StringBuilder sb = new StringBuilder();
    sb.append("Game: Texas Hold'em Poker\n");
    sb.append("Blinds: ").append(smallBlind).append("/").append(bigBlind).append("\n");
    sb.append("Phase: ").append(currentPhase).append("\n");
    sb.append("Pot: ").append(pot).append("\n");
    sb.append("Current bet to match: ").append(currentBetToMatch).append("\n");
    sb.append("Dealer button: seat ").append(dealerButtonIndex).append("\n\n");

    sb.append("Your seat: ").append(activePlayerId).append("\n");
    sb.append("Your hole cards: ").append(String.join(", ", holeCards)).append("\n");
    sb.append("Your stack: ").append(balances.getOrDefault(activePlayerId, 0)).append("\n\n");

    if (!communityCards.isEmpty()) {
      sb.append("Community cards: ").append(String.join(", ", communityCards)).append("\n\n");
    }

    sb.append("Table:\n");
    for (int i = 0; i < allPlayerIds.size(); i++) {
      String pid = allPlayerIds.get(i);
      sb.append("  Seat ").append(i).append(": ").append(pid);
      sb.append(" | Stack: ").append(balances.getOrDefault(pid, 0));
      sb.append(" | Bet: ").append(currentBets.getOrDefault(pid, 0));
      if (foldedPlayers.contains(pid)) {
        sb.append(" | FOLDED");
      }
      if (i == dealerButtonIndex) {
        sb.append(" | DEALER");
      }
      sb.append("\n");
    }
    return sb.toString();
  }

  /**
   * Mutable builder for constructing {@link PokerGameContext} instances.
   */
  public static class Builder {
    private String activePlayerId;
    private String currentPhase;
    private List<String> allPlayerIds = List.of();
    private final Map<String, Integer> balances = new LinkedHashMap<>();
    private final Map<String, Integer> currentBets = new LinkedHashMap<>();
    private Set<String> foldedPlayers = Set.of();
    private List<String> holeCards = List.of();
    private List<String> communityCards = List.of();
    private int pot;
    private int currentBetToMatch;
    private int smallBlind;
    private int bigBlind;
    private int dealerButtonIndex;

    public Builder activePlayerId(String val) { activePlayerId = val; return this; }
    public Builder currentPhase(String val) { currentPhase = val; return this; }
    public Builder allPlayerIds(List<String> val) { allPlayerIds = val; return this; }
    public Builder balance(String pid, int val) { balances.put(pid, val); return this; }
    public Builder currentBet(String pid, int val) { currentBets.put(pid, val); return this; }
    public Builder foldedPlayers(Set<String> val) { foldedPlayers = val; return this; }
    public Builder holeCards(List<String> val) { holeCards = val; return this; }
    public Builder communityCards(List<String> val) { communityCards = val; return this; }
    public Builder pot(int val) { pot = val; return this; }
    public Builder currentBetToMatch(int val) { currentBetToMatch = val; return this; }
    public Builder smallBlind(int val) { smallBlind = val; return this; }
    public Builder bigBlind(int val) { bigBlind = val; return this; }
    public Builder dealerButtonIndex(int val) { dealerButtonIndex = val; return this; }

    public PokerGameContext build() {
      Objects.requireNonNull(activePlayerId, "activePlayerId");
      Objects.requireNonNull(currentPhase, "currentPhase");
      return new PokerGameContext(this);
    }
  }
}
