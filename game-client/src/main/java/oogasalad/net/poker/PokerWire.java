package oogasalad.net.poker;

/** JSON {@code type} values for heads-up poker WebSocket messages. */
public final class PokerWire {

  public static final String JOIN = "join";
  public static final String JOINED = "joined";
  public static final String GAME_STARTED = "game_started";
  public static final String SNAPSHOT = "snapshot";
  public static final String PLAYER_ACTION = "player_action";
  public static final String ERROR = "error";

  private PokerWire() {}
}
