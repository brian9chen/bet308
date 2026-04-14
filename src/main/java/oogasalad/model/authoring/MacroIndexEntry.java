package oogasalad.model.authoring;

/**
 * One authoring macro entry read from {@code macros/&lt;tab&gt;/index.json}.
 *
 * @param label display string in the Macros menu
 * @param file classpath file name under the same folder (e.g. {@code standard_blackjack_deck.json})
 */
public record MacroIndexEntry(String label, String file) {}
