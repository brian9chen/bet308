package oogasalad.view;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import javafx.scene.Scene;
import javafx.scene.paint.Color;

/**
 * Shared JavaFX scene appearance for the app: loads the main stylesheet and sets the scene
 * letterbox fill so transitions do not flash the default white {@link Scene} background.
 *
 * @author Andrew Li
 */
public final class SceneTheme {

  private static final String BASE_STYLESHEET = "/css/game.css";
  private static final String DEFAULT_THEME_ID = "casino-night";
  /** Hex for {@link #APP_SCENE_FILL}; matches {@code .splash-screen} base in {@code /css/game.css}. */
  public static final String APP_SCENE_FILL_HEX = "#0a0818";
  /** Matches {@code .splash-screen} base in {@code /css/game.css}. */
  public static final Color APP_SCENE_FILL = Color.web(APP_SCENE_FILL_HEX);

  private static final List<ThemeDefinition> THEMES = List.of(
      new ThemeDefinition(
          DEFAULT_THEME_ID,
          "theme.option.casinoNight",
          null,
          APP_SCENE_FILL),
      new ThemeDefinition(
          "emerald-felt",
          "theme.option.emeraldFelt",
          "/css/theme-emerald-felt.css",
          Color.web("#04150f")),
      new ThemeDefinition(
          "copper-glow",
          "theme.option.copperGlow",
          "/css/theme-copper-glow.css",
          Color.web("#1b0f0a")));
  private static final Map<String, ThemeDefinition> THEMES_BY_ID =
      THEMES.stream().collect(Collectors.toUnmodifiableMap(ThemeDefinition::id, Function.identity()));
  private static final Set<String> MANAGED_STYLESHEET_URLS =
      java.util.stream.Stream.concat(
              java.util.stream.Stream.of(BASE_STYLESHEET),
              THEMES.stream()
                  .map(ThemeDefinition::stylesheetResource)
                  .filter(Objects::nonNull))
          .map(SceneTheme::stylesheetExternalForm)
          .filter(Objects::nonNull)
          .collect(Collectors.toUnmodifiableSet());

  private SceneTheme() {}

  public record ThemeDefinition(
      String id,
      String displayNameKey,
      String stylesheetResource,
      Color sceneFill) {}

  public static List<ThemeDefinition> availableThemes() {
    return THEMES;
  }

  public static String defaultThemeId() {
    return DEFAULT_THEME_ID;
  }

  public static String normalizeThemeId(String themeId) {
    return THEMES_BY_ID.containsKey(themeId) ? themeId : DEFAULT_THEME_ID;
  }

  public static void applyGameStylesheet(Scene scene) {
    applyGameStylesheet(scene, DEFAULT_THEME_ID);
  }

  public static void applyGameStylesheet(Scene scene, String themeId) {
    Objects.requireNonNull(scene, "scene");
    ThemeDefinition theme = THEMES_BY_ID.get(normalizeThemeId(themeId));
    scene.getStylesheets().removeIf(MANAGED_STYLESHEET_URLS::contains);
    addStylesheet(scene, BASE_STYLESHEET);
    if (theme.stylesheetResource() != null) {
      addStylesheet(scene, theme.stylesheetResource());
    }
    scene.setFill(theme.sceneFill());
  }

  private static void addStylesheet(Scene scene, String resourcePath) {
    String externalForm = stylesheetExternalForm(resourcePath);
    if (externalForm != null) {
      scene.getStylesheets().add(externalForm);
    }
  }

  private static String stylesheetExternalForm(String resourcePath) {
    var css = SceneTheme.class.getResource(resourcePath);
    return css == null ? null : css.toExternalForm();
  }
}
