package oogasalad.view.screens;

import oogasalad.net.AccountSession;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.function.Consumer;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import oogasalad.view.audio.GameSoundEffects;
/**
 * Account summary and actions for the profile route. Navigation and server writes are via
 * callbacks supplied by SceneManager.
 */
public final class AccountProfileScreen {

  private static final double AVATAR_PREVIEW_SIZE_PX = 96;
  private static final double AVATAR_PICKER_THUMB_PX = 56;

  public Scene buildScene(
      AccountSession session,
      ResourceBundle uiText,
      Runnable onBack,
      Runnable onSignIn,
      Runnable onOpenCloudSaves,
      Runnable onLogout,
      Runnable onOpenChipWallet,
      Consumer<String> onAvatarSelected,
      double width,
      double height) {
    Objects.requireNonNull(session, "session");
    Objects.requireNonNull(uiText, "uiText");
    Objects.requireNonNull(onBack, "onBack");
    Objects.requireNonNull(onSignIn, "onSignIn");
    Objects.requireNonNull(onOpenCloudSaves, "onOpenCloudSaves");
    Objects.requireNonNull(onLogout, "onLogout");
    Objects.requireNonNull(onOpenChipWallet, "onOpenChipWallet");
    Objects.requireNonNull(onAvatarSelected, "onAvatarSelected");

    Button backButton = new Button(uiText.getString("profile.back"));
    backButton.getStyleClass().addAll("action-btn", "btn-active");
    backButton.setOnAction(e -> onBack.run());

    VBox innerContent = new VBox(16);
    innerContent.setAlignment(Pos.CENTER);
    innerContent.setMaxWidth(620);
    innerContent.setPadding(new Insets(24, 28, 28, 28));
    innerContent.getStyleClass().add("account-profile-content-panel");

    if (session.isGuest()) {
      addGuestContent(innerContent, uiText, onSignIn, backButton);
    } else {
      addSignedInContent(
          innerContent, uiText, session, onOpenCloudSaves, onLogout, onOpenChipWallet,
          onAvatarSelected, backButton);
    }

    StackPane centerStack = new StackPane(innerContent);
    centerStack.setPadding(new Insets(0, 24, 0, 24));

    BorderPane root = new BorderPane();
    root.setCenter(centerStack);
    BorderPane.setAlignment(centerStack, Pos.CENTER);
    BorderPane.setMargin(centerStack, new Insets(96, 0, 48, 0));
    root.setPadding(new Insets(32));
    root.getStyleClass().add("splash-screen");
    return new Scene(root, width, height);
  }

  private static void addGuestContent(
      VBox innerContent, ResourceBundle uiText, Runnable onSignIn, Button backButton) {
    Label guestHintLabel = new Label(uiText.getString("profile.guestHint"));
    guestHintLabel.setWrapText(true);
    guestHintLabel.getStyleClass().add("splash-subtitle");
    guestHintLabel.setMaxWidth(480);

    Button signInButton = new Button(uiText.getString("profile.signIn"));
    signInButton.getStyleClass().addAll("action-btn", "btn-active");
    signInButton.setOnAction(e -> onSignIn.run());

    HBox soundRow = new HBox(soundEffectsToggle(uiText));
    soundRow.setAlignment(Pos.CENTER);

    innerContent.getChildren().addAll(guestHintLabel, soundRow, signInButton, backButton);
  }

  private static void addSignedInContent(
      VBox innerContent,
      ResourceBundle uiText,
      AccountSession session,
      Runnable onOpenCloudSaves,
      Runnable onLogout,
      Runnable onOpenChipWallet,
      Consumer<String> onAvatarSelected,
      Button backButton) {
    Label titleLabel = new Label(uiText.getString("profile.title"));
    titleLabel.getStyleClass().add("splash-title");

    Label avatarSectionLabel = new Label(uiText.getString("profile.selectAvatar"));
    avatarSectionLabel.getStyleClass().add("splash-subtitle");

    ImageView preview = buildCircularAvatarPreview(session.avatarId(), AVATAR_PREVIEW_SIZE_PX);
    preview.getStyleClass().add("account-profile-avatar-preview");

    ToggleGroup avatarToggleGroup = new ToggleGroup();
    FlowPane avatarPickerRow = new FlowPane(10, 10);
    avatarPickerRow.setAlignment(Pos.CENTER);
    for (String avatarId : AvatarCatalog.selectableAvatarIds()) {
      ToggleButton choice = new ToggleButton();
      choice.setToggleGroup(avatarToggleGroup);
      choice.setGraphic(buildCircularAvatarPreview(avatarId, AVATAR_PICKER_THUMB_PX));
      choice.getStyleClass().add("account-profile-avatar-choice");
      if (avatarId.equals(session.avatarId())) {
        choice.setSelected(true);
      }
      choice.setOnAction(
          e -> {
            if (choice.isSelected()) {
              onAvatarSelected.accept(avatarId);
            }
          });
      avatarPickerRow.getChildren().add(choice);
    }

    Button adjustChipsButton = new Button(uiText.getString("profile.adjustChipsButton"));
    adjustChipsButton.getStyleClass().addAll("action-btn", "btn-active");
    adjustChipsButton.setOnAction(e -> onOpenChipWallet.run());

    innerContent
        .getChildren()
        .addAll(
            titleLabel,
            avatarSectionLabel,
            preview,
            avatarPickerRow,
            labeledRow(uiText, "profile.displayName", nullToDash(session.displayName())),
            labeledRow(uiText, "profile.email", nullToDash(session.email())),
            labeledRow(uiText, "profile.chips", Long.toString(session.chipBalance())),
            labeledRow(uiText, "profile.language", nullToDash(session.languageCode())),
            labeledRow(uiText, "profile.userId", Long.toString(session.userId())),
            soundEffectsRow(uiText),
            adjustChipsButton);

    HBox signedInActionsRow = new HBox(12);
    signedInActionsRow.setAlignment(Pos.CENTER);

    Button cloudSavesButton = new Button(uiText.getString("splash.cloudSaves"));
    cloudSavesButton.getStyleClass().addAll("action-btn", "btn-active");
    cloudSavesButton.setOnAction(e -> onOpenCloudSaves.run());

    Button logoutButton = new Button(uiText.getString("splash.logout"));
    logoutButton.getStyleClass().addAll("action-btn", "btn-active");
    logoutButton.setOnAction(e -> onLogout.run());

    signedInActionsRow.getChildren().addAll(cloudSavesButton, logoutButton, backButton);
    innerContent.getChildren().add(signedInActionsRow);
  }

  private static ImageView buildCircularAvatarPreview(String avatarId, double diameterPx) {
    return AvatarCatalog.circularBundledAvatarImageView(avatarId, diameterPx)
        .orElseThrow(
            () ->
                new IllegalStateException(
                    "Bundled avatar images are missing; expected /avatars/*.jpg on classpath."));
  }

  private static String nullToDash(String s) {
    return s == null || s.isBlank() ? "—" : s;
  }

  private static HBox soundEffectsRow(ResourceBundle uiText) {
    HBox row = new HBox(soundEffectsToggle(uiText));
    row.setAlignment(Pos.CENTER);
    return row;
  }

  private static ToggleButton soundEffectsToggle(ResourceBundle uiText) {
    ToggleButton soundToggle = new ToggleButton(uiText.getString("game.soundEffects"));
    soundToggle.getStyleClass().addAll("action-btn", "sound-effects-toggle");
    soundToggle.setSelected(GameSoundEffects.isSoundEffectsEnabled());
    soundToggle
        .selectedProperty()
        .addListener((obs, was, now) -> GameSoundEffects.setSoundEffectsEnabled(Boolean.TRUE.equals(now)));
    String tipKey = "game.soundEffects.tooltip";
    if (uiText.containsKey(tipKey)) {
      soundToggle.setTooltip(new Tooltip(uiText.getString(tipKey)));
    }
    return soundToggle;
  }

  private static Label labeledRow(ResourceBundle uiText, String labelKey, String value) {
    String labelText = uiText.getString(labelKey);
    Label row = new Label(labelText + ": " + value);
    row.getStyleClass().add("splash-subtitle");
    row.setWrapText(true);
    row.setMaxWidth(560);
    return row;
  }
}
