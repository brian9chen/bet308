package oogasalad.view.authoring;

import java.util.Map;
import oogasalad.model.authoring.GameParameter;

/** Panel hook for ParamMacroApplier; implemented by ParamPanel. */
public interface ParamMacroLoadTarget {

  void load(Map<String, GameParameter> defs);
}
