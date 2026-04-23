package oogasalad.view.audio;

import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.scene.media.AudioClip;

/**
 * Short table sound effects loaded from classpath sound_effects (packaged from data/sound_effects).
 */
public final class GameSoundEffects {

  private static final Logger LOG = Logger.getLogger(GameSoundEffects.class.getName());

  private static final AudioClip CARD = load("/sound_effects/card.wav");
  private static final AudioClip WIN = load("/sound_effects/win.wav");
  private static final AudioClip LOSE = load("/sound_effects/lose.wav");
  private static final AudioClip BUTTON_CLICK = load("/sound_effects/buttonclick.wav");

  private static volatile boolean soundEffectsEnabled = true;

  private GameSoundEffects() {}

  /** Whether card, win, and lose clips may play. Defaults to true. */
  public static boolean isSoundEffectsEnabled() {
    return soundEffectsEnabled;
  }

  /** Enables or disables all table sound effects for this JVM session. */
  public static void setSoundEffectsEnabled(boolean enabled) {
    soundEffectsEnabled = enabled;
  }

  private static AudioClip load(String classpath) {
    var url = GameSoundEffects.class.getResource(classpath);
    if (url == null) {
      LOG.log(Level.FINE, "Missing sound resource: " + classpath);
      return null;
    }
    try {
      return new AudioClip(url.toExternalForm());
    } catch (RuntimeException ex) {
      LOG.log(Level.FINE, "Could not load sound: " + classpath, ex);
      return null;
    }
  }

  /** Plays once for a new card or a card that moved to a different zone. */
  public static void playCard() {
    play(CARD);
  }

  /** Plays when the round-end popup shows a win. */
  public static void playWin() {
    play(WIN);
  }

  /** Plays when the round-end popup shows a loss, bust, or fold. */
  public static void playLose() {
    play(LOSE);
  }

  /** Plays for primary-button clicks on UI buttons (splash and action rail). */
  public static void playButtonClick() {
    play(BUTTON_CLICK);
  }

  private static void play(AudioClip clip) {
    if (!soundEffectsEnabled || clip == null) {
      return;
    }
    clip.play();
  }
}
