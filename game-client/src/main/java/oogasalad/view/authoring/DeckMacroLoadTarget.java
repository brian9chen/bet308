package oogasalad.view.authoring;

import java.util.List;
import java.util.Map;
import oogasalad.model.authoring.DeckDefinition;

/**
 * Panel hook for DeckMacroApplier; implemented by TableCanvasPanel so tests can mock this
 * interface instead of JavaFX nodes.
 */
public interface DeckMacroLoadTarget {

  void loadDecks(
      Map<String, DeckDefinition> deckDefs,
      String deckSource,
      Map<String, List<Integer>> rankVals);
}
