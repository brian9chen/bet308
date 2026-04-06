package oogasalad.model.ecs;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Central store for entities (opaque numeric ids) and their {@link Component} instances.
 *
 * <p><strong>Contract vs. implementation:</strong> Callers depend only on this public surface.
 * Internal layout (today: one map per entity) may change—for example to columnar {@code Map<Class,
 * Map<Long, Component>>)—without altering method behavior, as long as these operations remain
 * consistent. Do not rely on object identity of internal collections.
 *
 * <p><strong>Component typing:</strong> Components are stored and retrieved by <em>exact</em>
 * runtime class ({@link Object#getClass()}). A value stored as a subtype is not returned when
 * querying a superclass or interface key.
 */
public final class World {

  private long nextEntityId = 1L;
  private final Map<Long, Map<Class<?>, Component>> entityComponents = new HashMap<>();
  private final Map<Class<?>, Map<Long, Component>> entitiesByComponentType = new HashMap<>();

  /**
   * Allocates a new unique entity id and an empty component set for that id.
   *
   * @return unique positive id for this world instance until the id space is exhausted
   * @throws IllegalStateException if no further ids can be issued (extremely unlikely in practice)
   */
  public long spawnEntity() {
    if (nextEntityId == Long.MAX_VALUE) {
      throw new IllegalStateException("Entity id space exhausted");
    }
    long id = nextEntityId++;
    entityComponents.put(id, new HashMap<>());
    return id;
  }

  /**
   * Removes an entity and every component attached to it from this world.
   *
   * <p>Idempotent: if {@code entityId} was never spawned or was already destroyed, there is no
   * effect.
   *
   * @param entityId id previously returned from {@link #spawnEntity()}
   */
  public void destroyEntity(long entityId) {
    Map<Class<?>, Component> detachedComponentBundle = entityComponents.remove(entityId);
    if (detachedComponentBundle == null) {
      return;
    }
    unregisterDetachedBundleFromComponentTypeIndex(entityId, detachedComponentBundle);
  }

  /**
   * Whether this world currently tracks {@code entityId} (spawned and not destroyed).
   *
   * @param entityId id to query
   * @return true if the id has an active component bundle
   */
  public boolean entityExists(long entityId) {
    return entityComponents.containsKey(entityId);
  }

  /**
   * Attaches a component to an entity, or replaces the existing component of the same concrete
   * type.
   *
   * @param entityId  id returned from {@link #spawnEntity()}
   * @param component non-null instance; keyed by {@code component.getClass()}
   * @throws IllegalArgumentException if {@code entityId} is not active (for example after {@link
   *     #destroyEntity(long)})
   */
  public void addComponent(long entityId, Component component) {
    Objects.requireNonNull(component, "component");
    Map<Class<?>, Component> bundle = bundleForActiveEntity(entityId);
    bundle.put(component.getClass(), component);
    entitiesByComponentType
        .computeIfAbsent(component.getClass(), ignoredClassKey -> new HashMap<>())
        .put(entityId, component);
  }

  /**
   * Looks up a component on an entity by exact type.
   *
   * @param entityId       id to query
   * @param componentType  non-null class token for {@code T}
   * @return the stored component, or empty if the entity is unknown, destroyed, or lacks that type
   */
  public <T extends Component> Optional<T> getComponent(long entityId, Class<T> componentType) {
    Objects.requireNonNull(componentType, "componentType");
    return componentsFor(entityId)
        .flatMap(bundle -> Optional.ofNullable(bundle.get(componentType)))
        .map(componentType::cast);
  }

  /**
   * Whether an entity exists and carries a component for the exact runtime class.
   *
   * @param entityId       id to query
   * @param componentType  non-null class token
   * @return false if the entity is unknown or the component type is not present
   */
  public boolean hasComponent(long entityId, Class<?> componentType) {
    Objects.requireNonNull(componentType, "componentType");
    return componentsFor(entityId)
        .map(bundle -> bundle.containsKey(componentType))
        .orElse(false);
  }

  /**
   * Returns a live, unmodifiable view of every active entity id that carries {@code componentType},
   * mapped to that entity's component instance.
   *
   * <p><strong>Exact type only:</strong> Keys are matched by identity with the runtime class used
   * when the component was {@linkplain #addComponent(long, Component) added} ({@code
   * component.getClass()}). Querying a superclass or interface yields an empty map even when
   * entities store compatible subtypes.
   *
   * <p><strong>Cast safety:</strong> Each row in {@code entitiesByComponentType} is populated only
   * through {@link #addComponent(long, Component)}, so every value in the row for {@code
   * componentType} is an instance of that exact class. The returned map is therefore cast to {@code
   * Map<Long, T>} without copying.
   *
   * @param componentType non-null class token for {@code T}
   * @return unmodifiable, live view; empty when no entities carry this exact type
   */
  @SuppressWarnings("unchecked")
  public <T extends Component> Map<Long, T> getEntitiesWithComponent(Class<T> componentType) {
    Objects.requireNonNull(componentType, "componentType");
    Map<Long, Component> entitiesHavingComponentType =
        entitiesByComponentType.getOrDefault(componentType, Map.of());
    Map<Long, T> entitiesHavingComponentTypeView = (Map<Long, T>) entitiesHavingComponentType;
    return Collections.unmodifiableMap(entitiesHavingComponentTypeView);
  }

  /**
   * @return the live component map for {@code entityId}, or empty if none
   */
  private Optional<Map<Class<?>, Component>> componentsFor(long entityId) {
    return Optional.ofNullable(entityComponents.get(entityId));
  }

  /**
   * @return the component map for a tracked entity
   * @throws IllegalArgumentException if the entity is not tracked (never spawned or destroyed)
   */
  private Map<Class<?>, Component> bundleForActiveEntity(long entityId) {
    return componentsFor(entityId)
        .orElseThrow(() -> new IllegalArgumentException("Unknown entity: " + entityId));
  }

  private void unregisterDetachedBundleFromComponentTypeIndex(
      long entityId, Map<Class<?>, Component> detachedComponentBundle) {
    detachedComponentBundle.forEach(
        (componentTypeKey, ignoredComponent) ->
            entitiesByComponentType.computeIfPresent(
                componentTypeKey,
                (ignoredTypeKey, entitiesHavingType) -> {
                  entitiesHavingType.remove(entityId);
                  return entitiesHavingType.isEmpty() ? null : entitiesHavingType;
                }));
  }
}
