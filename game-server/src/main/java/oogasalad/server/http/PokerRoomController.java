package oogasalad.server.http;

import io.javalin.http.Context;
import java.util.Map;
import java.util.UUID;

/** Creates empty poker room ids for clients to join over WebSocket. */
public final class PokerRoomController {

  public void createRoom(Context ctx) {
    String id = UUID.randomUUID().toString();
    JsonIo.writeJson(ctx, 201, Map.of("roomId", id));
  }
}
