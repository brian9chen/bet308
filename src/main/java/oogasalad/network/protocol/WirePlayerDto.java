package oogasalad.network.protocol;

/** @author Lydia Jung */
public record WirePlayerDto(
    String playerId,
    String role,
    String type,
    int balance,
    int currentBet,
    int score,
    boolean active) {}
