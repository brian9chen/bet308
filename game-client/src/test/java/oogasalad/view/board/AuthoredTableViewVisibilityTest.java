package oogasalad.view.board;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;
import javafx.application.Platform;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.runtime.CardInstance;
import oogasalad.model.runtime.GameState;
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
        tableView, new CardInstance("c1", "1_of_red", false), "owneronly", "P1");
    assertTrue(visible);
  }

  @Test
  void resolveVisibility_ownerOnly_OpponentSeesFaceDown() throws Exception {
    AuthoredTableView tableView = createView("P1");
    boolean visible = invokeResolveVisibility(
        tableView, new CardInstance("c1", "1_of_red", false), "owneronly", "P2");
    assertFalse(visible);
  }

  @Test
  void resolveVisibility_ownerOnly_OpponentSeesFaceUpWhenCardIsFaceUp() throws Exception {
    AuthoredTableView tableView = createView("P1");
    boolean visible = invokeResolveVisibility(
        tableView, new CardInstance("c1", "1_of_red", true), "owneronly", "P2");
    assertTrue(visible);
  }

  @Test
  void resolveVisibility_faceUp_AllCardsVisible() throws Exception {
    AuthoredTableView tableView = createView("P1");
    boolean visible = invokeResolveVisibility(
        tableView, new CardInstance("c1", "1_of_red", false), "faceup", "P2");
    assertTrue(visible);
  }

  @Test
  void resolveVisibility_faceDown_AllCardsHidden() throws Exception {
    AuthoredTableView tableView = createView("P1");
    boolean visible = invokeResolveVisibility(
        tableView, new CardInstance("c1", "1_of_red", true), "facedown", "P1");
    assertFalse(visible);
  }

  private static boolean invokeResolveVisibility(
      AuthoredTableView tableView, CardInstance card, String mode, String owner) throws Exception {
    Method method = AuthoredTableView.class.getDeclaredMethod(
        "resolveVisibility", CardInstance.class, String.class, String.class);
    method.setAccessible(true);
    return (boolean) method.invoke(tableView, card, mode, owner);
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
