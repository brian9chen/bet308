package oogasalad.view.board;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;
import javafx.application.Platform;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.runtime.CardInstance;
import oogasalad.model.runtime.GameState;
import oogasalad.model.runtime.PlayerState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * @author Lydia Jung
 */
class AuthoredTableViewVisibilityTest {

  @BeforeAll
  static void initJavaFx() {
    try {
      Platform.startup(() -> {});
    } catch (IllegalStateException ignored) {
    }
  }

  @Test
  void resolveVisibility_ownerOnly_OwnerSeesFaceUp() throws Exception {
    AuthoredTableView tableView = createView("P1");
    boolean visible = invokeResolveVisibility(
        tableView,
        new CardInstance("c1", "1_of_red", false),
        "owneronly",
        "P1",
        mockGameStateHumanVsHuman());
    assertTrue(visible);
  }

  @Test
  void resolveVisibility_ownerOnly_OpponentSeesFaceDown() throws Exception {
    AuthoredTableView tableView = createView("P1");
    boolean visible = invokeResolveVisibility(
        tableView,
        new CardInstance("c1", "1_of_red", false),
        "owneronly",
        "P2",
        mockGameStateHumanVsHuman());
    assertFalse(visible);
  }

  @Test
  void resolveVisibility_ownerOnly_HumanOpponentSeesFaceUpWhenCardIsFaceUp() throws Exception {
    AuthoredTableView tableView = createView("P1");
    boolean visible = invokeResolveVisibility(
        tableView,
        new CardInstance("c1", "1_of_red", true),
        "owneronly",
        "P2",
        mockGameStateHumanVsHuman());
    assertTrue(visible);
  }

  @Test
  void resolveVisibility_ownerOnly_AiOpponentAlwaysFaceDownWhenViewerIsHuman() throws Exception {
    AuthoredTableView tableView = createView("P1");
    boolean visible = invokeResolveVisibility(
        tableView,
        new CardInstance("c1", "1_of_red", true),
        "owneronly",
        "P2",
        mockGameStateHumanVsAi());
    assertFalse(visible);
  }

  @Test
  void resolveVisibility_faceUp_AllCardsVisible() throws Exception {
    AuthoredTableView tableView = createView("P1");
    boolean visible = invokeResolveVisibility(
        tableView,
        new CardInstance("c1", "1_of_red", false),
        "faceup",
        "P2",
        mockGameStateHumanVsHuman());
    assertTrue(visible);
  }

  @Test
  void resolveVisibility_faceDown_AllCardsHidden() throws Exception {
    AuthoredTableView tableView = createView("P1");
    boolean visible = invokeResolveVisibility(
        tableView,
        new CardInstance("c1", "1_of_red", true),
        "facedown",
        "P1",
        mockGameStateHumanVsHuman());
    assertFalse(visible);
  }

  private static GameState mockGameStateHumanVsHuman() {
    Map<String, PlayerState> players = new HashMap<>();
    players.put("P1", new PlayerState("P1", "Player", "human", 0));
    players.put("P2", new PlayerState("P2", "Player", "human", 0));
    GameState gameState = mock(GameState.class);
    when(gameState.players()).thenReturn(players);
    return gameState;
  }

  private static GameState mockGameStateHumanVsAi() {
    Map<String, PlayerState> players = new HashMap<>();
    players.put("P1", new PlayerState("P1", "Player", "human", 0));
    players.put("P2", new PlayerState("P2", "Player", "ai", 0));
    GameState gameState = mock(GameState.class);
    when(gameState.players()).thenReturn(players);
    return gameState;
  }

  private static boolean invokeResolveVisibility(
      AuthoredTableView tableView,
      CardInstance card,
      String mode,
      String owner,
      GameState gameState)
      throws Exception {
    Method method = AuthoredTableView.class.getDeclaredMethod(
        "resolveVisibility", CardInstance.class, String.class, String.class, GameState.class);
    method.setAccessible(true);
    return (boolean) method.invoke(tableView, card, mode, owner, gameState);
  }

  private static AuthoredTableView createView(String viewerPlayerId) {
    GameState gameState = mock(GameState.class);
    GameDefinition definition =
        new GameDefinition(Map.of(), Map.of(), Map.of(), Map.of(), null, Map.of(), List.of(), Map.of());
    when(gameState.definition()).thenReturn(definition);
    when(gameState.turnOrder()).thenReturn(List.of());
    when(gameState.roundResults()).thenReturn(Map.of());
    when(gameState.activePlayerId()).thenReturn(null);
    when(gameState.getVariable(anyString())).thenReturn(null);
    when(gameState.hasZone(anyString())).thenReturn(false);
    Map<String, PlayerState> defaultPlayers = new HashMap<>();
    defaultPlayers.put("P1", new PlayerState("P1", "Player", "human", 0));
    defaultPlayers.put("P2", new PlayerState("P2", "Player", "human", 0));
    when(gameState.players()).thenReturn(defaultPlayers);

    SeatLayoutStrategy seatLayout = mock(SeatLayoutStrategy.class);
    when(seatLayout.opponentCardFitWidth(anyDouble())).thenReturn(56.0);
    doAnswer(invocation -> {
      VBox root = invocation.getArgument(0);
      root.getChildren().clear();
      return null;
    }).when(seatLayout).assemble(
        org.mockito.ArgumentMatchers.any(VBox.class),
        org.mockito.ArgumentMatchers.any(Region.class),
        org.mockito.ArgumentMatchers.any(Region.class),
        org.mockito.ArgumentMatchers.any(Region.class),
        org.mockito.ArgumentMatchers.any(),
        anyString());

    ResourceBundle uiText = ResourceBundle.getBundle("i18n.English");
    PotDisplay potDisplay = new PotDisplay(uiText) {
      @Override
      public void refresh(GameState gameState) {}
    };
    return new AuthoredTableView(gameState, 72, viewerPlayerId, uiText, seatLayout, potDisplay);
  }
}
