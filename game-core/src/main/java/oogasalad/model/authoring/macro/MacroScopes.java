package oogasalad.model.authoring.macro;

/**
 * Classpath prefixes under {@code /macros/…} for tab-scoped authoring macros. Each folder contains
 * {@code index.json} plus macro payload files.
 *
 * @author Andrew Li
 */
public final class MacroScopes {

  public static final String META = "macros/meta";
  public static final String DECKS = "macros/decks";
  public static final String ZONES = "macros/zones";
  public static final String PLAYERS = "macros/players";
  public static final String PARAMS = "macros/params";
  public static final String POOLS = "macros/pools";
  public static final String CARD_EFFECTS = "macros/cardEffects";
  public static final String PHASES = "macros/phases";

  private MacroScopes() {}
}
