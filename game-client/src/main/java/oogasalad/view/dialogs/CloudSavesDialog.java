package oogasalad.view.dialogs;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.function.Consumer;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextInputDialog;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.config.GameDefinitionLoader;
import oogasalad.model.config.GameValidator;
import oogasalad.net.ApiException;
import oogasalad.net.ApiModels.SaveListResponse;
import oogasalad.net.ApiModels.SaveResponse;
import oogasalad.net.ApiModels.SaveWriteRequest;
import oogasalad.net.GameServerClient;

/**
 * Modal dialog for listing, uploading, downloading, and deleting cloud game saves. The server
 * enforces a small quota (two slots); this UI surfaces {@code quota} / {@code used} so players
 * know before they upload. Uploaded JSON is validated client-side against
 * {@link GameValidator} so malformed files never reach the server.
 *
 * @author Andrew Li
 */
public final class CloudSavesDialog {

  private static final int SCHEMA_VERSION = 1;
  private static final double CLOUD_SAVES_PREF_WIDTH = 936;
  private static final double CLOUD_SAVES_PREF_HEIGHT = 480;
  private static final int SAVES_LIST_MIN_HEIGHT = 220;
  private static final int ROOT_V_SPACING = 12;
  private static final int ROOT_EDGE_PADDING = 16;
  private static final int ACTION_ROW_H_GAP = 8;
  private static final String VALIDATION_ERROR_PREFIX = "[ERROR]";

  private CloudSavesDialog() {
  }

  private static void copyStylesheetsOntoScene(Scene targetScene, Window styleSourceWindow) {
    applyResolvedStylesheets(targetScene.getStylesheets(), styleSourceWindow);
  }

  private static void copyStylesheetsOntoDialogPane(
      DialogPane dialogPane, Window styleSourceWindow) {
    applyResolvedStylesheets(dialogPane.getStylesheets(), styleSourceWindow);
  }

  /**
   * Mirrors the source window's stylesheets onto {@code target} when present, otherwise falls back
   * to the bundled {@code game.css}. Centralizes the lookup so dialogs and child scenes inherit
   * the same theme as the parent window without duplicating the resolution logic.
   */
  private static void applyResolvedStylesheets(
      ObservableList<String> target, Window styleSourceWindow) {
    if (styleSourceWindow != null
        && styleSourceWindow.getScene() != null
        && !styleSourceWindow.getScene().getStylesheets().isEmpty()) {
      target.setAll(styleSourceWindow.getScene().getStylesheets());
      return;
    }
    var url = CloudSavesDialog.class.getResource("/css/game.css");
    if (url != null) {
      target.add(url.toExternalForm());
    }
  }

  public static void show(
      Window owner,
      ResourceBundle uiText,
      GameServerClient client,
      String token,
      Consumer<Path> onPlay,
      Consumer<Path> onOpenInAuthoring) {
    Objects.requireNonNull(client, "client");
    Objects.requireNonNull(token, "token");
    Objects.requireNonNull(onPlay, "onPlay");
    Objects.requireNonNull(onOpenInAuthoring, "onOpenInAuthoring");

    Stage stage = new Stage();
    stage.initOwner(owner);
    stage.initModality(Modality.WINDOW_MODAL);
    stage.setTitle(uiText.getString("cloud.title"));

    Label quotaLabel = new Label();
    ListView<SaveResponse> list = new ListView<>();
    list.setCellFactory(lv -> new ListCell<>() {
      @Override
      protected void updateItem(SaveResponse item, boolean empty) {
        super.updateItem(item, empty);
        if (empty || item == null) {
          setText(null);
        } else {
          setText(
              String.format(
                  uiText.getString("cloud.saveRowFormat"),
                  item.name(),
                  item.id(),
                  item.schemaVersion()));
        }
      }
    });

    Runnable refresh = () -> {
      Task<SaveListResponse> task = new Task<>() {
        @Override
        protected SaveListResponse call() {
          return client.listSaves(token);
        }
      };
      task.setOnSucceeded(e -> {
        SaveListResponse r = task.getValue();
        quotaLabel.setText(uiText.getString("cloud.quotaLine")
            .formatted(r.used(), r.quota()));
        list.getItems().setAll(r.saves());
      });
      task.setOnFailed(e -> alertError(owner, uiText, task.getException()));
      new Thread(task, "oogasalad-cloud-list").start();
    };

    Button refreshBtn = new Button(uiText.getString("cloud.refresh"));
    refreshBtn.getStyleClass().add("action-btn");
    refreshBtn.setOnAction(e -> refresh.run());

    Button uploadBtn = new Button(uiText.getString("cloud.upload"));
    uploadBtn.getStyleClass().addAll("action-btn", "btn-active");
    uploadBtn.setOnAction(e -> handleUpload(stage, owner, uiText, client, token, refresh));

    Button playBtn = new Button(uiText.getString("cloud.play"));
    playBtn.getStyleClass().addAll("action-btn", "btn-active");
    playBtn.setOnAction(e -> downloadSelectedThen(stage, owner, client, token,
        list.getSelectionModel().getSelectedItem(), onPlay, uiText));

    Button editBtn = new Button(uiText.getString("cloud.openInAuthoring"));
    editBtn.getStyleClass().addAll("action-btn", "btn-active");
    editBtn.setOnAction(e -> downloadSelectedThen(stage, owner, client, token,
        list.getSelectionModel().getSelectedItem(), onOpenInAuthoring, uiText));

    Button deleteBtn = new Button(uiText.getString("cloud.delete"));
    deleteBtn.getStyleClass().add("action-btn");
    deleteBtn.setOnAction(e -> {
      SaveResponse sel = list.getSelectionModel().getSelectedItem();
      if (sel == null) {
        return;
      }
      Task<Void> del = new Task<>() {
        @Override
        protected Void call() {
          client.deleteSave(token, sel.id());
          return null;
        }
      };
      del.setOnSucceeded(ev -> refresh.run());
      del.setOnFailed(ev -> alertError(owner, uiText, del.getException()));
      new Thread(del, "oogasalad-cloud-delete").start();
    });

    Button closeBtn = new Button(uiText.getString("cloud.close"));
    closeBtn.getStyleClass().addAll("action-btn", "btn-active");
    closeBtn.setOnAction(e -> stage.close());

    Label hint = new Label(uiText.getString("cloud.hint"));
    hint.setWrapText(true);
    hint.getStyleClass().add("splash-subtitle");
    hint.setMaxWidth(Double.MAX_VALUE);

    quotaLabel.getStyleClass().add("chip-count-label");
    quotaLabel.setMaxWidth(Double.MAX_VALUE);

    HBox row = new HBox(ACTION_ROW_H_GAP, refreshBtn, uploadBtn, playBtn, editBtn, deleteBtn, closeBtn);
    row.getStyleClass().add("cloud-saves-actions");

    VBox root = new VBox(ROOT_V_SPACING, hint, quotaLabel, list, row);
    root.getStyleClass().add("cloud-saves-root");
    root.setPadding(new Insets(ROOT_EDGE_PADDING));
    root.setPrefSize(CLOUD_SAVES_PREF_WIDTH, CLOUD_SAVES_PREF_HEIGHT);

    VBox.setVgrow(list, Priority.ALWAYS);
    list.setMinHeight(SAVES_LIST_MIN_HEIGHT);

    Scene scene = new Scene(root);
    copyStylesheetsOntoScene(scene, owner);
    stage.setScene(scene);
    refresh.run();
    stage.showAndWait();
  }

  private static void handleUpload(
      Stage stage,
      Window owner,
      ResourceBundle uiText,
      GameServerClient client,
      String token,
      Runnable refresh) {
    FileChooser chooser = new FileChooser();
    chooser.setTitle(uiText.getString("cloud.chooseJson"));
    chooser
        .getExtensionFilters()
        .add(new FileChooser.ExtensionFilter(uiText.getString("cloud.fileTypeJson"), "*.json"));
    java.io.File f = chooser.showOpenDialog(stage);
    if (f == null) {
      return;
    }

    String rawJson;
    JsonElement payload;
    try {
      rawJson = Files.readString(f.toPath(), StandardCharsets.UTF_8);
      payload = JsonParser.parseString(rawJson);
    } catch (IOException | RuntimeException ex) {
      alertInvalidJson(
          owner,
          uiText,
          List.of(uiText.getString("cloud.invalidJsonGeneric") + " " + ex.getMessage()));
      return;
    }

    // Re-use the authoring-side validator so only real GameDefinitions hit the cloud.
    List<String> issues = validateAsGameDefinition(rawJson);
    if (!issues.isEmpty()) {
      alertInvalidJson(owner, uiText, issues);
      return;
    }

    TextInputDialog nameDlg = new TextInputDialog(f.getName().replace(".json", ""));
    nameDlg.setTitle(uiText.getString("cloud.saveNameTitle"));
    nameDlg.setHeaderText(uiText.getString("cloud.saveNameHeader"));
    nameDlg.setContentText(uiText.getString("cloud.saveNamePrompt"));
    nameDlg.initOwner(stage);
    copyStylesheetsOntoDialogPane(nameDlg.getDialogPane(), stage);
    var nameResult = nameDlg.showAndWait();
    if (nameResult.isEmpty() || nameResult.get().isBlank()) {
      return;
    }
    String saveName = nameResult.get().trim();

    Task<Void> up = new Task<>() {
      @Override
      protected Void call() {
        client.createSave(token, new SaveWriteRequest(saveName, SCHEMA_VERSION, payload));
        return null;
      }
    };
    up.setOnSucceeded(ev -> refresh.run());
    up.setOnFailed(ev -> alertError(owner, uiText, up.getException()));
    new Thread(up, "oogasalad-cloud-upload").start();
  }

  private static List<String> validateAsGameDefinition(String rawJson) {
    try {
      GameDefinition def = new GameDefinitionLoader().loadFromString(rawJson);
      List<String> issues = new GameValidator().validate(def);
      return issues.stream()
          .filter(i -> i.startsWith(VALIDATION_ERROR_PREFIX))
          .toList();
    } catch (RuntimeException ex) {
      return List.of(VALIDATION_ERROR_PREFIX + " " + ex.getMessage());
    }
  }

  private static void downloadSelectedThen(
      Stage stage,
      Window owner,
      GameServerClient client,
      String token,
      SaveResponse sel,
      Consumer<Path> after,
      ResourceBundle uiText) {
    if (sel == null) {
      return;
    }
    Task<Path> load = new Task<>() {
      @Override
      protected Path call() throws IOException {
        SaveResponse full = client.getSave(token, sel.id());
        Path tmp = Files.createTempFile("oogasalad-cloud-", ".json");
        tmp.toFile().deleteOnExit();
        Files.writeString(tmp, full.payload().toString(), StandardCharsets.UTF_8);
        return tmp;
      }
    };
    load.setOnSucceeded(ev -> {
      stage.close();
      after.accept(load.getValue());
    });
    load.setOnFailed(ev -> alertError(owner, uiText, load.getException()));
    new Thread(load, "oogasalad-cloud-download").start();
  }

  private static void alertError(Window owner, ResourceBundle uiText, Throwable t) {
    String msg = t instanceof ApiException ae ? ae.getMessage()
        : (t != null ? t.getMessage() : uiText.getString("common.error"));
    Alert a = new Alert(Alert.AlertType.ERROR, msg, ButtonType.OK);
    a.initOwner(owner);
    a.setHeaderText(null);
    copyStylesheetsOntoDialogPane(a.getDialogPane(), owner);
    a.showAndWait();
  }

  private static void alertInvalidJson(Window owner, ResourceBundle uiText, List<String> issues) {
    String body = String.join("\n", issues);
    Alert a = new Alert(Alert.AlertType.ERROR, body, ButtonType.OK);
    a.initOwner(owner);
    a.setTitle(uiText.getString("cloud.invalidJsonTitle"));
    a.setHeaderText(uiText.getString("cloud.invalidJsonHeader"));
    copyStylesheetsOntoDialogPane(a.getDialogPane(), owner);
    a.showAndWait();
  }
}
