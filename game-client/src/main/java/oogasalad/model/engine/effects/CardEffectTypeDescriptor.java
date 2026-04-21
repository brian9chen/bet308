package oogasalad.model.engine.effects;

import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Self-describing metadata for a {@link CardEffectHandler}. This is the single source of truth
 * shared between the runtime ({@link CardEffectRegistry} dispatch) and the authoring UI
 * ({@code CardEffectsPanel} dropdowns and parameter forms), so the two cannot drift apart.
 *
 * @param id stable string identifier used in JSON (e.g. {@code "skipNext"})
 * @param displayName human-friendly name shown in the authoring UI
 * @param description short explanation for help text
 * @param supportedTriggers triggers under which this effect is meaningful — the UI restricts
 *     trigger choices and {@link CardEffectValidator} rejects mismatches
 * @param params ordered list of parameters the handler accepts
 */
public record CardEffectTypeDescriptor(
    String id,
    String displayName,
    String description,
    Set<CardEffectTrigger> supportedTriggers,
    List<ParamSpec> params
) {

  public CardEffectTypeDescriptor {
    Objects.requireNonNull(id, "id");
    if (id.isBlank()) {
      throw new IllegalArgumentException("id must not be blank");
    }
    displayName = displayName == null || displayName.isBlank() ? id : displayName;
    description = description == null ? "" : description;
    supportedTriggers = supportedTriggers == null || supportedTriggers.isEmpty()
        ? Set.of(CardEffectTrigger.ON_PLAY)
        : Set.copyOf(supportedTriggers);
    params = params == null ? List.of() : List.copyOf(params);
  }

  /** Returns true when this effect declares the given trigger as supported. */
  public boolean supports(CardEffectTrigger trigger) {
    return trigger != null && supportedTriggers.contains(trigger);
  }
}
