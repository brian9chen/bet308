package oogasalad.network.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import oogasalad.network.NetworkJson;
import oogasalad.network.protocol.ClientRuntimeStateSnapshot;
import oogasalad.network.protocol.LobbySnapshot;

/**
 * @author Lydia Jung
 */
public final class NetworkGameClient implements AutoCloseable {

  private final Socket socket;
  private final Writer out;
  private final BufferedReader in;
  private final Thread readerThread;
  private final AtomicBoolean closed = new AtomicBoolean();

  public NetworkGameClient(String host, int port, NetworkSessionHandler handler) throws IOException {
    Objects.requireNonNull(host, "host");
    Objects.requireNonNull(handler, "handler");
    Socket s = new Socket();
    s.connect(new InetSocketAddress(host, port), 10_000);
    this.socket = s;
    this.out = new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8);
    this.in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
    this.readerThread =
        new Thread(() -> readLoop(handler), "oogasalad-network-client-read");
    this.readerThread.setDaemon(true);
    this.readerThread.start();
  }

  private void readLoop(NetworkSessionHandler handler) {
    try {
      String line;
      while (!closed.get() && (line = in.readLine()) != null) {
        JsonObject root = NetworkJson.parseObject(line);
        String type = root.get("type").getAsString();
        switch (type) {
          case "lobbyJoined" -> {
            LobbySnapshot lobby =
                NetworkJson.gson().fromJson(root.get("lobby"), LobbySnapshot.class);
            handler.onLobbyJoined(lobby, root.get("yourPlayerId").getAsString());
          }
          case "lobbyUpdate" -> {
            LobbySnapshot lobby =
                NetworkJson.gson().fromJson(root.get("lobby"), LobbySnapshot.class);
            handler.onLobbyUpdate(lobby);
          }
          case "gameStarted" -> {
            List<String> order = parseHumanOrder(root.get("allHumanPlayerIds").getAsJsonArray());
            handler.onGameStarted(
                new JoinedPayload(
                    root.get("playerId").getAsString(),
                    root.get("definitionJson").getAsString(),
                    order));
          }
          case "state" -> {
            ClientRuntimeStateSnapshot snap =
                NetworkJson.gson()
                    .fromJson(root.get("snapshot"), ClientRuntimeStateSnapshot.class);
            handler.onState(snap);
          }
          case "error" -> handler.onError(root.get("message").getAsString());
          default -> handler.onError("Unknown message type: " + type);
        }
      }
    } catch (IOException e) {
      if (!closed.get()) {
        handler.onError(e.getMessage() != null ? e.getMessage() : "Connection closed");
      }
    }
  }

  private static List<String> parseHumanOrder(JsonArray arr) {
    List<String> order = new ArrayList<>();
    for (var el : arr) {
      order.add(el.getAsString());
    }
    return order;
  }

  public void sendJoinLobby(String playerDisplayName, String gameFileName) throws IOException {
    JsonObject o = new JsonObject();
    o.addProperty("type", "joinLobby");
    o.addProperty("playerDisplayName", playerDisplayName);
    o.addProperty("gameFileName", gameFileName);
    writeLine(o.toString());
  }

  public void sendStartGame() throws IOException {
    JsonObject o = new JsonObject();
    o.addProperty("type", "startGame");
    writeLine(o.toString());
  }

  public void sendAction(String actionName, Map<String, Object> data) throws IOException {
    JsonObject o = new JsonObject();
    o.addProperty("type", "action");
    o.addProperty("actionName", actionName);
    if (data == null || data.isEmpty()) {
      o.add("data", JsonNull.INSTANCE);
    } else {
      o.add("data", NetworkJson.gson().toJsonTree(data));
    }
    writeLine(o.toString());
  }

  private synchronized void writeLine(String line) throws IOException {
    out.write(line);
    out.write('\n');
    out.flush();
  }

  @Override
  public void close() throws IOException {
    closed.set(true);
    try {
      socket.close();
    } finally {
      readerThread.interrupt();
    }
  }
}
