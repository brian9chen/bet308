package oogasalad.model.authoring;

import oogasalad.model.authoring.profile.AiProfile;
import oogasalad.model.authoring.profile.EngineProfile;
import oogasalad.model.authoring.profile.TableLayout;

/**
 * Metadata about the authored game, used by the authoring UI, game selection screens, the AI
 * subsystem, and the table view layer to pick the correct strategies without sniffing the game
 * name or filename.
 *
 * @param name display name of the game
 * @param description short description of the game
 * @param minPlayers minimum number of human players
 * @param maxPlayers maximum number of human players
 * @param category game category (e.g. "casino", "shedding", "matching")
 * @param icon icon file name or path
 * @param engineProfile engine flavor required at runtime
 * @param aiProfile which AI strategy / LLM prompt builder applies (or {@link AiProfile#NONE})
 * @param tableLayout seat layout strategy the view layer should render with
 * @author Michael Lei
 * @author Andrew Li
 */
public record GameMeta(
    String name,
    String description,
    int minPlayers,
    int maxPlayers,
    String category,
    String icon,
    EngineProfile engineProfile,
    AiProfile aiProfile,
    TableLayout tableLayout
) {

  /** Compact constructor: any null profile/layout is normalized to its default. */
  public GameMeta {
    if (engineProfile == null) {
      engineProfile = EngineProfile.GENERIC;
    }
    if (aiProfile == null) {
      aiProfile = AiProfile.NONE;
    }
    if (tableLayout == null) {
      tableLayout = TableLayout.ROWS;
    }
  }

  /**
   * Backwards-compatible constructor for callers that pre-date the profile/layout fields.
   * Equivalent to the canonical constructor with profile defaults
   * ({@link EngineProfile#GENERIC}, {@link AiProfile#NONE}, {@link TableLayout#ROWS}).
   */
  public GameMeta(
      String name,
      String description,
      int minPlayers,
      int maxPlayers,
      String category,
      String icon) {
    this(name, description, minPlayers, maxPlayers, category, icon, null, null, null);
  }
}
