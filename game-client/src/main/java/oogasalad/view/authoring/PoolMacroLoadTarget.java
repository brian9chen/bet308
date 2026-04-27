package oogasalad.view.authoring;

import java.util.Map;
import oogasalad.model.authoring.PoolDefinition;

/** Panel hook for PoolMacroApplier; implemented by PoolPanel. */
public interface PoolMacroLoadTarget {

  void load(Map<String, PoolDefinition> defs);
}
