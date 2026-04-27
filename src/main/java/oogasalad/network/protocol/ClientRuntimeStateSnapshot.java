package oogasalad.network.protocol;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * @author Lydia Jung
 */
public final class ClientRuntimeStateSnapshot {

  private String currentPhase;
  private String activePlayerId;
  private Map<String, List<WireCardDto>> zoneCards = new LinkedHashMap<>();
  private Map<String, WirePlayerDto> players = new LinkedHashMap<>();
  private List<String> turnOrder = new ArrayList<>();
  private Map<String, Object> variables = new LinkedHashMap<>();
  private Map<String, Object> params = new LinkedHashMap<>();
  private Map<String, Integer> pools = new LinkedHashMap<>();
  private Map<String, String> roundResults = new LinkedHashMap<>();
  private Map<String, Map<String, Object>> seatBettingByPlayer = new LinkedHashMap<>();

  private boolean awaitingInput;
  private String pendingPlayerId;
  private List<String> allowedActions = new ArrayList<>();
  private Map<String, Object> pendingActionInputs = new LinkedHashMap<>();

  public String getCurrentPhase() {
    return currentPhase;
  }

  public void setCurrentPhase(String currentPhase) {
    this.currentPhase = currentPhase;
  }

  public String getActivePlayerId() {
    return activePlayerId;
  }

  public void setActivePlayerId(String activePlayerId) {
    this.activePlayerId = activePlayerId;
  }

  public Map<String, List<WireCardDto>> getZoneCards() {
    return zoneCards;
  }

  public void setZoneCards(Map<String, List<WireCardDto>> zoneCards) {
    this.zoneCards = zoneCards != null ? zoneCards : new LinkedHashMap<>();
  }

  public Map<String, WirePlayerDto> getPlayers() {
    return players;
  }

  public void setPlayers(Map<String, WirePlayerDto> players) {
    this.players = players != null ? players : new LinkedHashMap<>();
  }

  public List<String> getTurnOrder() {
    return turnOrder;
  }

  public void setTurnOrder(List<String> turnOrder) {
    this.turnOrder = turnOrder != null ? turnOrder : new ArrayList<>();
  }

  public Map<String, Object> getVariables() {
    return variables;
  }

  public void setVariables(Map<String, Object> variables) {
    this.variables = variables != null ? variables : new LinkedHashMap<>();
  }

  public Map<String, Object> getParams() {
    return params;
  }

  public void setParams(Map<String, Object> params) {
    this.params = params != null ? params : new LinkedHashMap<>();
  }

  public Map<String, Integer> getPools() {
    return pools;
  }

  public void setPools(Map<String, Integer> pools) {
    this.pools = pools != null ? pools : new LinkedHashMap<>();
  }

  public Map<String, String> getRoundResults() {
    return roundResults;
  }

  public void setRoundResults(Map<String, String> roundResults) {
    this.roundResults = roundResults != null ? roundResults : new LinkedHashMap<>();
  }

  public Map<String, Map<String, Object>> getSeatBettingByPlayer() {
    return seatBettingByPlayer;
  }

  public void setSeatBettingByPlayer(Map<String, Map<String, Object>> seatBettingByPlayer) {
    this.seatBettingByPlayer =
        seatBettingByPlayer != null ? seatBettingByPlayer : new LinkedHashMap<>();
  }

  public boolean isAwaitingInput() {
    return awaitingInput;
  }

  public void setAwaitingInput(boolean awaitingInput) {
    this.awaitingInput = awaitingInput;
  }

  public String getPendingPlayerId() {
    return pendingPlayerId;
  }

  public void setPendingPlayerId(String pendingPlayerId) {
    this.pendingPlayerId = pendingPlayerId;
  }

  public List<String> getAllowedActions() {
    return allowedActions;
  }

  public void setAllowedActions(List<String> allowedActions) {
    this.allowedActions = allowedActions != null ? allowedActions : new ArrayList<>();
  }

  public Map<String, Object> getPendingActionInputs() {
    return pendingActionInputs;
  }

  public void setPendingActionInputs(Map<String, Object> pendingActionInputs) {
    this.pendingActionInputs =
        pendingActionInputs != null ? pendingActionInputs : new LinkedHashMap<>();
  }
}
