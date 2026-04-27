package oogasalad.view.authoring;

import java.util.Map;
import oogasalad.model.authoring.ZoneDefinition;

/** Panel hook for ZoneMacroApplier; implemented by TableCanvasPanel. */
public interface ZoneMacroLoadTarget {

  void loadZones(Map<String, ZoneDefinition> zoneDefs);
}
