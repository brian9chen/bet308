package oogasalad.util;

import oogasalad.model.config.GameConfig;

/**
 * Loads game configuration from an external source.
 *
 * <p>JSONLoader can implement this interface to provide config-backed engine setup.
 *
 * @author Carrie Hang
 */
@FunctionalInterface
public interface ConfigLoader {

  /**
   * @return loaded game configuration
   */
  GameConfig load();
}
