package oogasalad.network.server;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;
import java.util.logging.Logger;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.config.GameDefinitionLoader;
import oogasalad.model.config.GameValidator;
import oogasalad.network.NetworkJson;

/**
 * @author Lydia Jung
 */
public final class NetworkGameServer {

  private static final Logger LOG = Logger.getLogger(NetworkGameServer.class.getName());

  private NetworkGameServer() {}

  public static void main(String[] args) throws Exception {
    if (args.length < 2) {
      System.err.println("Usage: NetworkGameServer <port> <path-to-game.json>");
      System.exit(1);
    }
    int port = Integer.parseInt(args[0]);
    Path definitionPath = Path.of(args[1]);
    new NetworkGameServer().serveLobby(port, definitionPath);
  }

  public void serveLobby(int port, Path definitionPath) throws IOException {
    GameDefinitionLoader loader = new GameDefinitionLoader();
    GameDefinition definition = loader.load(definitionPath);
    new GameValidator().validateAndLog(LOG, definitionPath.toString(), definition);
    String definitionJson = Files.readString(definitionPath, StandardCharsets.UTF_8);

    LobbyRoom.PathHolder pathHolder = new LobbyRoom.PathHolder(definitionPath);
    LobbyRoom lobby = new LobbyRoom(pathHolder, definition, definitionJson);

    try (ServerSocket serverSocket = new ServerSocket(port)) {
      LOG.info("Lobby listening on " + port + " for " + definitionPath);
      while (true) {
        Socket socket = serverSocket.accept();
        Thread clientThread =
            new Thread(
                () -> handleClientSocket(socket, lobby, definitionPath),
                "lobby-client-" + socket.getRemoteSocketAddress());
        clientThread.setDaemon(true);
        clientThread.start();
      }
    }
  }

  private void handleClientSocket(Socket socket, LobbyRoom lobby, Path definitionPath) {
    LobbyRoom.ConnectedPlayer cp = null;
    try (socket) {
      BufferedReader in =
          new BufferedReader(
              new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
      BufferedWriter out =
          new BufferedWriter(
              new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));

      String firstLine = in.readLine();
      if (firstLine == null) {
        return;
      }
      JsonObject join = NetworkJson.parseObject(firstLine);
      if (!"joinLobby".equals(join.get("type").getAsString())) {
        writeError(out, "Expected joinLobby as first message");
        return;
      }
      String displayName = join.get("playerDisplayName").getAsString().trim();
      String gameFileName = join.get("gameFileName").getAsString();
      Path requested = Path.of(gameFileName).getFileName();
      if (!requested.equals(definitionPath.getFileName())) {
        writeError(out, "gameFileName must match the game this server was started with");
        return;
      }

      try {
        cp = lobby.register(displayName, out);
      } catch (IllegalArgumentException | IllegalStateException e) {
        writeError(out, e.getMessage());
        return;
      }

      lobby.sendLobbyJoined(cp);
      lobby.broadcastLobbyUpdate();

      String line;
      while ((line = in.readLine()) != null) {
        JsonObject msg = NetworkJson.parseObject(line);
        String type = msg.get("type").getAsString();
        switch (type) {
          case "startGame" -> {
            try {
              lobby.requestStart(cp.playerId);
            } catch (IllegalStateException e) {
              writeError(out, e.getMessage());
            } catch (IOException e) {
              writeError(out, e.getMessage());
            }
          }
          case "action" -> {
            if (!msg.has("actionName")) {
              writeError(out, "actionName required");
              continue;
            }
            String actionName = msg.get("actionName").getAsString();
            Map<String, Object> data = parseDataMap(msg.get("data"));
            lobby.handleAction(cp.playerId, actionName, data);
          }
          default -> writeError(out, "Unsupported message: " + type);
        }
      }
    } catch (IOException e) {
      LOG.fine("Client handler: " + e.getMessage());
    } finally {
      if (cp != null) {
        lobby.removePlayerIfLobby(cp);
      }
    }
  }

  private static Map<String, Object> parseDataMap(JsonElement dataEl) {
    if (dataEl == null || dataEl.isJsonNull()) {
      return null;
    }
    @SuppressWarnings("unchecked")
    Map<String, Object> raw = NetworkJson.gson().fromJson(dataEl, Map.class);
    return raw;
  }

  private static void writeError(BufferedWriter out, String message) throws IOException {
    JsonObject o = new JsonObject();
    o.addProperty("type", "error");
    o.addProperty("message", Objects.requireNonNull(message));
    out.write(o.toString());
    out.write('\n');
    out.flush();
  }
}
