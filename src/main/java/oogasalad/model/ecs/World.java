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
 * Internally the world maintains a synchronized pair of indices (entity-major and
 * component-major) so single-entity and type-wide queries stay cheap. Do not rely on object
 * identity of returned collections.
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
   * <p>An entity spawned but never given components still has an empty bundle; removal clears the
   * entity-major row only and does not touch the component-major index, which had no entries for
   * that id.
   *
   * @param entityId id previously returned from {@link #spawnEntity()}
   */
  public void destroyEntity(long entityId) {
    Map<Class<?>, Component> detachedComponentBundle = entityComponents.remove(entityId);
    if (detachedComponentBundle == null) {
      return;
    }
    removeEntityFromAllComponentTypeRows(entityId, detachedComponentBundle);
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
    Class<?> runtimeType = component.getClass();
    bundle.put(runtimeType, component);
    registerEntityUnderComponentType(entityId, runtimeType, component);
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
   * <p><strong>Exact type only:</strong> The lookup uses reference equality on the {@link Class}
   * object used as the map key. That key is always the value of {@code component.getClass()} at
   * {@linkplain #addComponent(long, Component) add} time. Querying a <em>superclass or
   * interface</em> (for example passing {@code CharSequence.class} when instances are {@code
   * String}) always produces an <em>empty</em> map. That behavior is deliberate; it is easy to
   * mistake for a bug if teammates expect polymorphic matching.
   *
   * <p><strong>Structural privacy:</strong> The returned map does not support {@code put}, {@code
   * remove}, or {@code clear}. The world may still add or remove entries as entities and components
   * change, and those changes are visible through the same view.
   *
   * <p><strong>Cast safety:</strong> Each row is filled only through {@link #addComponent(long,
   * Component)}, so every value in the row for {@code componentType} is an instance of that exact
   * class. The view is cast to {@code Map<Long, T>} without copying.
   *
   * @param componentType non-null class token for {@code T}
   * @return unmodifiable, live view; empty when no entities carry this exact type
   * @apiNote Do not pass an interface type or abstract superclass unless components were literally
   *     added with that same {@code Class} token (which {@link Object#getClass()} never produces
   *     for concrete instances). Prefer querying the concrete component class.
   */
  public <T extends Component> Map<Long, T> getEntitiesWithComponent(Class<T> componentType) {
    Objects.requireNonNull(componentType, "componentType");
    return unmodifiableLiveRowForComponentType(componentType);
  }

  private Optional<Map<Class<?>, Component>> componentsFor(long entityId) {
    return Optional.ofNullable(entityComponents.get(entityId));
  }

  private Map<Class<?>, Component> bundleForActiveEntity(long entityId) {
    return componentsFor(entityId)
        .orElseThrow(() -> new IllegalArgumentException("Unknown entity: " + entityId));
  }

  private void registerEntityUnderComponentType(
      long entityId, Class<?> runtimeType, Component component) {
    entitiesByComponentType
        .computeIfAbsent(runtimeType, ignoredKey -> new HashMap<>())
        .put(entityId, component);
  }

  private void removeEntityFromAllComponentTypeRows(
      long entityId, Map<Class<?>, Component> componentsFormerlyOnEntity) {
    componentsFormerlyOnEntity.forEach(
        (componentTypeKey, ignoredComponent) ->
            entitiesByComponentType.computeIfPresent(
                componentTypeKey,
                (ignoredTypeKey, entityIdsHavingThisType) -> {
                  entityIdsHavingThisType.remove(entityId);
                  return entityIdsHavingThisType.isEmpty() ? null : entityIdsHavingThisType;
                }));
  }

  @SuppressWarnings("unchecked")
  private <T extends Component> Map<Long, T> unmodifiableLiveRowForComponentType(
      Class<T> componentType) {
    Map<Long, Component> entityIdsHavingType =
        entitiesByComponentType.getOrDefault(componentType, Map.of());
    return Collections.unmodifiableMap((Map<Long, T>) entityIdsHavingType);
  }
}
