package oogasalad.model.runtime;

import java.util.Objects;

/**
 * Mutable runtime state for a single player. Tracks balance, current bet, active status, and
 * descriptive metadata.
 *
 * @author Michael Lei
 */
public class PlayerState {

  private final String playerId;
  private final String role;
  private final String type;
  private int balance;
  private int currentBet;
  private int score;
  private boolean active = true;

  /**
   * @param playerId unique player identifier
   * @param role descriptive role (e.g. "Player", "Dealer")
   * @param type player type ("human", "ai", "llm")
   * @param balance starting chip balance
   */
  public PlayerState(String playerId, String role, String type, int balance) {
    this.playerId = Objects.requireNonNull(playerId, "playerId");
    this.role = role != null ? role : "Player";
    this.type = type != null ? type : "human";
    this.balance = balance;
  }

  public String playerId() {
    return playerId;
  }

  public String role() {
    return role;
  }

  public String type() {
    return type;
  }

  public int balance() {
    return balance;
  }

  public void setBalance(int balance) {
    this.balance = balance;
  }

  public void addBalance(int delta) {
    this.balance += delta;
  }

  public int currentBet() {
    return currentBet;
  }

  public void setCurrentBet(int bet) {
    this.currentBet = bet;
  }

  public int score() {
    return score;
  }

  public void setScore(int score) {
    this.score = score;
  }

  public void addScore(int delta) {
    this.score += delta;
  }

  public boolean isActive() {
    return active;
  }

  public void setActive(boolean active) {
    this.active = active;
  }

  @Override
  public String toString() {
    return playerId + "(role=" + role + ", balance=" + balance
        + ", bet=" + currentBet + ", score=" + score + ")";
  }
}
