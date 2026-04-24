package oogasalad.net;

/**
 * JSON {@code type} discriminator values for multiplayer WebSocket messages (any authored game).
 *
 * @author Brian Chen
 */
public final class GameWire {

  public static final String JOIN = "join";
  public static final String JOINED = "joined";
  public static final String GAME_STARTED = "game_started";
  public static final String SNAPSHOT = "snapshot";
  public static final String PLAYER_ACTION = "player_action";
  public static final String ERROR = "error";
  /** Lobby / seating updates before {@link #GAME_STARTED}. */
  public static final String LOBBY = "lobby";
  /** Host closed the room (e.g. a player disconnected). */
  public static final String ROOM_CLOSED = "room_closed";

  private GameWire() {}
}
