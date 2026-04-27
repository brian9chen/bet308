package oogasalad.model.ai.profile;

import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import oogasalad.model.authoring.profile.AiProfile;

/**
 * Registry for AI profile support modules.
 *
 * @author Allen Yao
 */
public final class AiProfileSupportRegistry {

  private final Map<AiProfile, AiProfileSupport> byProfile = new EnumMap<>(AiProfile.class);

  /**
   * Registers support for one AI profile.
   *
   * @param support profile support to register
   */
  public void register(AiProfileSupport support) {
    Objects.requireNonNull(support, "support");
    AiProfile profile = Objects.requireNonNull(support.profile(), "profile");
    if (byProfile.containsKey(profile)) {
      throw new IllegalStateException("AI profile support already registered: " + profile.id());
    }
    byProfile.put(profile, support);
  }

  /**
   * Finds support for a profile.
   *
   * @param profile AI profile
   * @return matching support, or empty when unregistered
   */
  public Optional<AiProfileSupport> find(AiProfile profile) {
    if (profile == null) {
      return Optional.empty();
    }
    return Optional.ofNullable(byProfile.get(profile));
  }

  /**
   * Returns support for a profile or throws.
   *
   * @param profile AI profile
   * @return matching support
   */
  public AiProfileSupport require(AiProfile profile) {
    return find(profile).orElseThrow(() ->
        new IllegalArgumentException("No AI support registered for profile: " + profile));
  }

  /**
   * Returns whether support is registered for a profile.
   *
   * @param profile AI profile
   * @return true when registered
   */
  public boolean contains(AiProfile profile) {
    return profile != null && byProfile.containsKey(profile);
  }

  /**
   * Returns registered profile supports.
   *
   * @return immutable support collection
   */
  public Collection<AiProfileSupport> all() {
    return Collections.unmodifiableCollection(byProfile.values());
  }

  /**
   * Returns the number of registered supports.
   *
   * @return support count
   */
  public int size() {
    return byProfile.size();
  }

  /**
   * Creates a registry containing standard Poker and UNO profile support.
   *
   * @return registry with built-in profile supports
   */
  public static AiProfileSupportRegistry withBuiltins() {
    AiProfileSupportRegistry registry = new AiProfileSupportRegistry();
    BuiltinAiProfileSupport.registerAll(registry);
    return registry;
  }
}
