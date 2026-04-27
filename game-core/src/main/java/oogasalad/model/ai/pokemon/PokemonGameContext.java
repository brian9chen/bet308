package oogasalad.model.ai.pokemon;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import oogasalad.model.ai.GameContext;
import oogasalad.model.authoring.CardTemplate;
import oogasalad.model.runtime.CardInstance;
import oogasalad.model.runtime.GameState;
import oogasalad.model.runtime.PlayerState;
import oogasalad.model.runtime.ZoneState;
import oogasalad.model.runtime.battle.BattleCardState;
import oogasalad.model.runtime.battle.BattleRoster;
import oogasalad.model.runtime.battle.TypeEffectiveness;

/**
 * Game-context snapshot for the Pokémon-style battler AI. Captures the AI's active card with its
 * available moves, the opponent's active card, and bench cards on both sides — enough for a
 * greedy fallback to pick the best move and target.
 *
 * @author Michael Lei
 */
public final class PokemonGameContext implements GameContext {

  /** A move the AI's active Pokémon can use. */
  public record Move(int index, String name, String type, int power, String kind, String status) {}

  /** A snapshot of one card on the board. */
  public record BoardCard(
      String instanceId, String cardTypeId, String name, String type,
      int currentHp, int maxHp, boolean fainted) {}

  private final String activePlayerId;
  private final String opponentId;
  private final String currentPhase;
  private final List<String> allPlayerIds;
  private final Map<String, Integer> playerBalances;
  private final BoardCard ownActive;
  private final BoardCard opponentActive;
  private final List<BoardCard> ownBench;
  private final List<BoardCard> opponentBench;
  private final List<Move> ownMoves;

  private PokemonGameContext(Builder b) {
    this.activePlayerId = b.activePlayerId;
    this.opponentId = b.opponentId;
    this.currentPhase = b.currentPhase;
    this.allPlayerIds = List.copyOf(b.allPlayerIds);
    this.playerBalances = Collections.unmodifiableMap(new LinkedHashMap<>(b.playerBalances));
    this.ownActive = b.ownActive;
    this.opponentActive = b.opponentActive;
    this.ownBench = List.copyOf(b.ownBench);
    this.opponentBench = List.copyOf(b.opponentBench);
    this.ownMoves = List.copyOf(b.ownMoves);
  }

  /** Snapshots the live state into an AI context centered on {@code aiSeatId}. */
  public static PokemonGameContext fromGameState(GameState state, String aiSeatId) {
    Objects.requireNonNull(state, "state");
    Objects.requireNonNull(aiSeatId, "aiSeatId");

    String opponent = pickOpponent(state, aiSeatId);
    Builder b = new Builder()
        .activePlayerId(aiSeatId)
        .opponentId(opponent)
        .currentPhase(state.currentPhase() != null ? state.currentPhase() : "")
        .allPlayerIds(new ArrayList<>(state.turnOrder()));

    for (PlayerState ps : state.players().values()) {
      b.playerBalance(ps.playerId(), ps.score());
    }

    b.ownActive(snapshotActive(state, aiSeatId));
    b.opponentActive(snapshotActive(state, opponent));
    b.ownBench(snapshotBench(state, aiSeatId));
    b.opponentBench(snapshotBench(state, opponent));
    b.ownMoves(extractMoves(state, b.ownActive));

    return b.build();
  }

  private static String pickOpponent(GameState state, String aiSeatId) {
    for (String pid : state.turnOrder()) {
      if (!pid.equals(aiSeatId)) {
        return pid;
      }
    }
    return "";
  }

  private static BoardCard snapshotActive(GameState state, String pid) {
    String zoneId = "active_" + pid;
    if (!state.hasZone(zoneId)) {
      return null;
    }
    ZoneState zs = state.zone(zoneId);
    if (zs.isEmpty()) {
      return null;
    }
    return toBoardCard(state, zs.peekTop());
  }

  private static List<BoardCard> snapshotBench(GameState state, String pid) {
    String zoneId = "bench_" + pid;
    List<BoardCard> result = new ArrayList<>();
    if (!state.hasZone(zoneId)) {
      return result;
    }
    for (CardInstance ci : state.zone(zoneId).cards()) {
      result.add(toBoardCard(state, ci));
    }
    return result;
  }

  private static BoardCard toBoardCard(GameState state, CardInstance ci) {
    CardTemplate t = state.getCardTemplate(ci.cardTypeId());
    String name = t != null && t.name() != null ? t.name() : ci.cardTypeId();
    String type = (t != null && t.tags() != null && !t.tags().isEmpty()) ? t.tags().getFirst() : "";
    BattleRoster roster = state.battleRoster();
    BattleCardState bcs = roster.get(ci.instanceId());
    int cur = bcs == null ? 0 : bcs.currentHp();
    int max = bcs == null ? 0 : bcs.maxHp();
    boolean fainted = bcs != null && bcs.isFainted();
    return new BoardCard(ci.instanceId(), ci.cardTypeId(), name, type, cur, max, fainted);
  }

  private static List<Move> extractMoves(GameState state, BoardCard active) {
    List<Move> result = new ArrayList<>();
    if (active == null) {
      return result;
    }
    CardTemplate t = state.getCardTemplate(active.cardTypeId());
    if (t == null || t.tags() == null) {
      return result;
    }
    int idx = 0;
    for (String tag : t.tags()) {
      if (tag == null || !tag.startsWith("move:")) {
        continue;
      }
      String[] parts = tag.split(":", -1);
      String name = field(parts, 1);
      String type = field(parts, 2);
      int power;
      try {
        power = Integer.parseInt(field(parts, 3));
      } catch (NumberFormatException e) {
        power = 0;
      }
      String kind = field(parts, 4);
      String status = field(parts, 5);
      result.add(new Move(idx, name, type, power, kind.isBlank() ? "damage" : kind, status));
      idx++;
    }
    return result;
  }

  private static String field(String[] parts, int i) {
    return i < parts.length ? parts[i] : "";
  }

  // ── GameContext interface ──────────────────────────────────────────────────

  @Override public String gameType() { return "pokemon"; }
  @Override public String activePlayerId() { return activePlayerId; }
  @Override public String currentPhase() { return currentPhase; }
  @Override public List<String> allPlayerIds() { return allPlayerIds; }
  @Override public Map<String, Integer> playerBalances() { return playerBalances; }

  @Override
  public String toPromptFragment() {
    StringBuilder sb = new StringBuilder();
    sb.append("Game: Pokémon Battler\nPhase: ").append(currentPhase).append("\n");
    sb.append("Your active: ").append(formatCard(ownActive)).append("\n");
    sb.append("Opponent active: ").append(formatCard(opponentActive)).append("\n");
    sb.append("Your bench: ").append(formatBench(ownBench)).append("\n");
    sb.append("Opponent bench: ").append(formatBench(opponentBench)).append("\n");
    sb.append("Your available moves:\n");
    for (Move m : ownMoves) {
      sb.append("  - useMove").append(m.index() + 1)
          .append(": ").append(m.name()).append(" (")
          .append(m.type()).append(", ")
          .append(m.kind());
      if (m.power() > 0) {
        sb.append(", power=").append(m.power());
      }
      if (!m.status().isBlank()) {
        sb.append(", status=").append(m.status());
      }
      sb.append(")\n");
    }
    return sb.toString();
  }

  private static String formatCard(BoardCard c) {
    if (c == null) {
      return "(none)";
    }
    return c.name() + " [" + c.type() + "] " + c.currentHp() + "/" + c.maxHp() + " HP"
        + (c.fainted() ? " (fainted)" : "");
  }

  private static String formatBench(List<BoardCard> bench) {
    if (bench.isEmpty()) {
      return "(empty)";
    }
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < bench.size(); i++) {
      if (i > 0) sb.append(", ");
      sb.append(formatCard(bench.get(i)));
    }
    return sb.toString();
  }

  // ── Pokémon-specific accessors ────────────────────────────────────────────

  public String opponentId() { return opponentId; }
  public BoardCard ownActive() { return ownActive; }
  public BoardCard opponentActive() { return opponentActive; }
  public List<BoardCard> ownBench() { return ownBench; }
  public List<BoardCard> opponentBench() { return opponentBench; }
  public List<Move> ownMoves() { return ownMoves; }

  /**
   * Picks the move with the highest expected damage against the opponent's active card. Heals are
   * preferred when the AI's HP is below 1/3 max. Status moves are preferred against full-HP
   * opponents. Returns {@code null} when no moves are available.
   */
  public Move pickBestMove() {
    if (ownMoves.isEmpty()) {
      return null;
    }
    if (ownActive != null && ownActive.maxHp() > 0
        && ownActive.currentHp() <= ownActive.maxHp() / 3) {
      for (Move m : ownMoves) {
        if ("heal".equalsIgnoreCase(m.kind())) {
          return m;
        }
      }
    }
    String defenderType = opponentActive != null ? opponentActive.type() : "";
    String attackerType = ownActive != null ? ownActive.type() : "";
    Move best = null;
    double bestScore = -1;
    for (Move m : ownMoves) {
      double score;
      if ("damage".equalsIgnoreCase(m.kind())) {
        double mul = TypeEffectiveness.multiplier(m.type(), defenderType);
        double stab = TypeEffectiveness.stab(m.type(), attackerType);
        score = m.power() * mul * stab;
      } else if ("heal".equalsIgnoreCase(m.kind())) {
        score = m.power() * 0.6;
      } else {
        score = m.power() > 0 ? m.power() : 30;
      }
      if (score > bestScore) {
        bestScore = score;
        best = m;
      }
    }
    return best;
  }

  /** First non-fainted bench card, or null when all bench Pokémon are fainted. */
  public BoardCard firstHealthyBench() {
    for (BoardCard c : ownBench) {
      if (!c.fainted()) {
        return c;
      }
    }
    return null;
  }

  // ── Builder ───────────────────────────────────────────────────────────────

  public static class Builder {
    private String activePlayerId;
    private String opponentId = "";
    private String currentPhase = "";
    private List<String> allPlayerIds = List.of();
    private final Map<String, Integer> playerBalances = new LinkedHashMap<>();
    private BoardCard ownActive;
    private BoardCard opponentActive;
    private List<BoardCard> ownBench = List.of();
    private List<BoardCard> opponentBench = List.of();
    private List<Move> ownMoves = List.of();

    public Builder activePlayerId(String v) { activePlayerId = v; return this; }
    public Builder opponentId(String v) { opponentId = v; return this; }
    public Builder currentPhase(String v) { currentPhase = v; return this; }
    public Builder allPlayerIds(List<String> v) { allPlayerIds = v; return this; }
    public Builder playerBalance(String pid, int v) { playerBalances.put(pid, v); return this; }
    public Builder ownActive(BoardCard v) { ownActive = v; return this; }
    public Builder opponentActive(BoardCard v) { opponentActive = v; return this; }
    public Builder ownBench(List<BoardCard> v) { ownBench = v; return this; }
    public Builder opponentBench(List<BoardCard> v) { opponentBench = v; return this; }
    public Builder ownMoves(List<Move> v) { ownMoves = v; return this; }

    public PokemonGameContext build() {
      Objects.requireNonNull(activePlayerId, "activePlayerId");
      return new PokemonGameContext(this);
    }
  }
}
