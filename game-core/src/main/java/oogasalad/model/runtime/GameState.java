package oogasalad.model.runtime;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import oogasalad.model.authoring.CardTemplate;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.GameParameter;
import oogasalad.model.authoring.PlayerDefinition;
import oogasalad.model.authoring.PoolDefinition;
import oogasalad.model.authoring.ZoneDefinition;
import oogasalad.model.runtime.battle.BattleRoster;

/**
 * Complete mutable runtime state for an authored game session. Holds all zones, players,
 * parameters, and runtime variables. This is the single source of truth during gameplay.
 *
 * @author Michael Lei
 * @author Brian Chen
 */
public class GameState {

  /**
   * The last voluntary betting action a seat committed in the current betting street.
   *
   * @param kind   {@code fold}, {@code check}, or {@code bet} (call/raise totals as chip amount)
   * @param amount total chips committed by the seat this street when {@code kind} is {@code bet};
   *               {@code null} for fold and check
   */
  public record SeatBettingAction(String kind, Integer amount) {

    public SeatBettingAction {
      Objects.requireNonNull(kind, "kind");
    }
  }

  private final GameDefinition definition;
  private final Map<String, ZoneState> zones = new LinkedHashMap<>();
  private final Map<String, PlayerState> players = new LinkedHashMap<>();
  private final List<String> turnOrder = new ArrayList<>();
  private final Map<String, Object> params = new LinkedHashMap<>();
  private final Map<String, Object> variables = new LinkedHashMap<>();
  private final Map<String, String> roundResults = new LinkedHashMap<>();
  private final Map<String, SeatBettingAction> seatBettingActions = new LinkedHashMap<>();
  private final Map<String, Integer> pools = new LinkedHashMap<>();
  private final BattleRoster battleRoster = new BattleRoster();
  private final Random random;
  private String currentPhase;
  private String activePlayerId;
  private int cardInstanceCounter;

  /**
   * Initializes a game session from a definition and a list of human player names.
   *
   * @param definition the authored game definition
   * @param dynamicPlayerNames player names provided at runtime (from the UI)
   * @param random entropy source for shuffling
   */
  public GameState(GameDefinition definition, List<String> dynamicPlayerNames, Random random) {
    this.definition = Objects.requireNonNull(definition, "definition");
    this.random = Objects.requireNonNull(random, "random");
    initializeParams();
    initializePlayers(dynamicPlayerNames);
    initializeZones();
    initializePools();
  }

  private void initializeParams() {
    if (definition.params() == null) {
      return;
    }
    for (Map.Entry<String, GameParameter> entry : definition.params().entrySet()) {
      params.put(entry.getKey(), entry.getValue().defaultValue());
    }
  }

  private void initializePlayers(List<String> dynamicPlayerNames) {
    List<PlayerState> dealerPlayers = new ArrayList<>();
    List<PlayerState> nonDealerStatic = new ArrayList<>();

    if (definition.players() != null) {
      for (Map.Entry<String, PlayerDefinition> entry : definition.players().entrySet()) {
        PlayerDefinition pd = entry.getValue();
        PlayerState ps = new PlayerState(pd.id(), pd.role(), pd.type(), pd.balance());
        if ("Dealer".equals(pd.role())) {
          dealerPlayers.add(ps);
        } else {
          nonDealerStatic.add(ps);
        }
      }
    }

    for (PlayerState ps : dealerPlayers) {
      players.put(ps.playerId(), ps);
    }

    PlayerDefinition template = definition.playerTemplate();
    if (template != null && dynamicPlayerNames != null) {
      for (String name : dynamicPlayerNames) {
        if (!players.containsKey(name)) {
          players.put(
              name, new PlayerState(name, template.role(), template.type(), template.balance()));
        }
      }
    }

    for (PlayerState ps : nonDealerStatic) {
      if (!players.containsKey(ps.playerId())) {
        players.put(ps.playerId(), ps);
      }
    }

    for (PlayerState ps : players.values()) {
      if (!"Dealer".equals(ps.role())) {
        turnOrder.add(ps.playerId());
      }
    }
  }

  private void initializeZones() {
    if (definition.zones() == null) {
      return;
    }
    for (Map.Entry<String, ZoneDefinition> entry : definition.zones().entrySet()) {
      ZoneDefinition zd = entry.getValue();
      if (zd.perPlayer()) {
        for (String pid : turnOrder) {
          String zoneId = zd.id() + "_" + pid;
          zones.put(zoneId, new ZoneState(zoneId));
        }
      } else {
        zones.put(zd.id(), new ZoneState(zd.id()));
      }
    }
  }

  private void initializePools() {
    if (definition.pools() == null) {
      return;
    }
    for (Map.Entry<String, PoolDefinition> entry : definition.pools().entrySet()) {
      pools.put(entry.getKey(), entry.getValue().initialValue());
    }
  }

  /**
   * Creates a new card instance from a card type template.
   *
   * @param cardTypeId the card type to instantiate
   * @param faceUp initial visibility
   * @return a new {@link CardInstance} with a unique runtime id
   */
  public CardInstance createCardInstance(String cardTypeId, boolean faceUp) {
    String instanceId = "card_" + (cardInstanceCounter++);
    return new CardInstance(instanceId, cardTypeId, faceUp);
  }

  /** Used when mirroring authoritative server state (e.g. network play). */
  public int cardInstanceCounter() {
    return cardInstanceCounter;
  }

  /** Aligns with server so new instances do not collide after snapshot apply. */
  public void setCardInstanceCounter(int value) {
    this.cardInstanceCounter = Math.max(0, value);
  }

  /** Replaces runtime variables from a network snapshot (full map). */
  public void replaceVariables(Map<String, Object> next) {
    variables.clear();
    if (next != null) {
      variables.putAll(next);
    }
  }

  /** Replaces round result labels from a snapshot. */
  public void replaceRoundResults(Map<String, String> next) {
    roundResults.clear();
    if (next != null) {
      roundResults.putAll(next);
    }
  }

  /** Replaces seat betting actions from a network snapshot. */
  public void replaceSeatBettingActions(Map<String, SeatBettingAction> next) {
    seatBettingActions.clear();
    if (next != null) {
      seatBettingActions.putAll(next);
    }
  }

  public ZoneState zone(String zoneId) {
    ZoneState z = zones.get(zoneId);
    if (z == null) {
      throw new IllegalArgumentException("Unknown zone: " + zoneId);
    }
    return z;
  }

  public boolean hasZone(String zoneId) {
    return zones.containsKey(zoneId);
  }

  public PlayerState player(String playerId) {
    PlayerState p = players.get(playerId);
    if (p == null) {
      throw new IllegalArgumentException("Unknown player: " + playerId);
    }
    return p;
  }

  public Object getVariable(String name) {
    return variables.get(name);
  }

  public void setVariable(String name, Object value) {
    variables.put(name, value);
  }

  public Object getParam(String name) {
    return params.get(name);
  }

  public void setParam(String name, Object value) {
    params.put(name, value);
  }

  public CardTemplate getCardTemplate(String cardTypeId) {
    return definition.cardTypes().get(cardTypeId);
  }

  public GameDefinition definition() {
    return definition;
  }

  public Map<String, ZoneState> zones() {
    return Collections.unmodifiableMap(zones);
  }

  public Map<String, PlayerState> players() {
    return Collections.unmodifiableMap(players);
  }

  public List<String> turnOrder() {
    return Collections.unmodifiableList(turnOrder);
  }

  public String currentPhase() {
    return currentPhase;
  }

  public void setCurrentPhase(String phase) {
    this.currentPhase = phase;
  }

  public String activePlayerId() {
    return activePlayerId;
  }

  public void setActivePlayerId(String id) {
    this.activePlayerId = id;
  }

  public Random random() {
    return random;
  }

  public Map<String, String> roundResults() {
    return Collections.unmodifiableMap(roundResults);
  }

  public void setRoundResult(String playerId, String result) {
    roundResults.put(playerId, result);
  }

  public void clearRoundResults() {
    roundResults.clear();
  }

  /** Records the last betting action committed by a seat this street. */
  public void setSeatBettingAction(String playerId, String kind, Integer amount) {
    Objects.requireNonNull(playerId, "playerId");
    seatBettingActions.put(playerId, new SeatBettingAction(kind, amount));
  }

  /** Returns the last betting action committed by the seat this street, or {@code null}. */
  public SeatBettingAction seatBettingAction(String playerId) {
    return seatBettingActions.get(playerId);
  }

  /** Clears per-seat betting actions (called at the start of each new street or hand). */
  public void clearSeatBettingActions() {
    seatBettingActions.clear();
  }

  public Map<String, Object> params() {
    return Collections.unmodifiableMap(params);
  }

  public Map<String, Object> variables() {
    return Collections.unmodifiableMap(variables);
  }

  // ── Pool accessors ──────────────────────────────────────────────────────────

  public int poolValue(String poolId) {
    Integer val = pools.get(poolId);
    if (val == null) {
      throw new IllegalArgumentException("Unknown pool: " + poolId);
    }
    return val;
  }

  public void setPoolValue(String poolId, int value) {
    if (!pools.containsKey(poolId)) {
      throw new IllegalArgumentException("Unknown pool: " + poolId);
    }
    pools.put(poolId, value);
  }

  public void addToPool(String poolId, int amount) {
    setPoolValue(poolId, poolValue(poolId) + amount);
  }

  public boolean hasPool(String poolId) {
    return pools.containsKey(poolId);
  }

  public Map<String, Integer> pools() {
    return Collections.unmodifiableMap(pools);
  }

  /**
   * Returns the side-table tracking per-card battle state (HP, statuses, stat stages). Empty for
   * non-battle games; populated by Pokémon-style action handlers via {@code initBattleCard}.
   */
  public BattleRoster battleRoster() {
    return battleRoster;
  }

  /** Resets all pools to their initial values. */
  public void resetPools() {
    if (definition.pools() == null) {
      return;
    }
    for (Map.Entry<String, PoolDefinition> entry : definition.pools().entrySet()) {
      pools.put(entry.getKey(), entry.getValue().initialValue());
    }
  }
}
