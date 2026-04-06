package oogasalad.model.ecs;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WorldTest {

  private static final long NEVER_SPAWNED_ID = 9_876_543_210L;

  @Test
  void spawnEntity_addMockComponent_retrievesSameInstance() {
    World world = new World();
    long entityId = world.spawnEntity();
    MockComponent attached = new MockComponent();
    world.addComponent(entityId, attached);

    assertTrue(world.hasComponent(entityId, MockComponent.class));
    assertSame(attached, world.getComponent(entityId, MockComponent.class).orElseThrow());
  }

  @Test
  void destroyEntity_removesEntityAndComponents() {
    World world = new World();
    long entityId = world.spawnEntity();
    world.addComponent(entityId, new MockComponent());

    world.destroyEntity(entityId);

    assertFalse(world.entityExists(entityId));
    assertTrue(world.getComponent(entityId, MockComponent.class).isEmpty());
  }

  @Test
  void entityExists_trueForSpawned_falseForUnknownId() {
    World world = new World();
    assertFalse(world.entityExists(NEVER_SPAWNED_ID));

    long first = world.spawnEntity();
    long second = world.spawnEntity();
    assertTrue(world.entityExists(first));
    assertTrue(world.entityExists(second));

    assertFalse(world.entityExists(NEVER_SPAWNED_ID));
  }

  @Test
  void addComponent_throwsWhenEntityDestroyed() {
    World world = new World();
    long entityId = world.spawnEntity();
    world.destroyEntity(entityId);

    IllegalArgumentException ex =
        assertThrows(
            IllegalArgumentException.class,
            () -> world.addComponent(entityId, new MockComponent()));
    assertEquals("Unknown entity: " + entityId, ex.getMessage());
  }

  @Test
  void addComponent_throwsWhenEntityNeverSpawned() {
    World world = new World();

    assertThrows(
        IllegalArgumentException.class,
        () -> world.addComponent(NEVER_SPAWNED_ID, new MockComponent()));
  }

  @Test
  void addComponent_rejectsNullComponent() {
    World world = new World();
    long entityId = world.spawnEntity();

    assertThrows(NullPointerException.class, () -> world.addComponent(entityId, null));
  }

  @Test
  void getComponent_and_hasComponent_rejectNullType() {
    World world = new World();
    long entityId = world.spawnEntity();

    assertThrows(NullPointerException.class, () -> world.getComponent(entityId, null));
    assertThrows(NullPointerException.class, () -> world.hasComponent(entityId, null));
  }

  @Test
  void destroyEntity_isIdempotent() {
    World world = new World();
    long entityId = world.spawnEntity();
    world.destroyEntity(entityId);

    assertDoesNotThrow(() -> world.destroyEntity(entityId));
    assertFalse(world.entityExists(entityId));
  }

  @Test
  void destroyEntity_onNeverSpawnedId_isNoOp() {
    World world = new World();

    assertDoesNotThrow(() -> world.destroyEntity(NEVER_SPAWNED_ID));
    assertFalse(world.entityExists(NEVER_SPAWNED_ID));
  }

  @Test
  void addComponent_sameType_replacesPreviousInstance() {
    World world = new World();
    long entityId = world.spawnEntity();
    MockComponent first = new MockComponent();
    MockComponent second = new MockComponent();
    world.addComponent(entityId, first);
    world.addComponent(entityId, second);

    assertSame(second, world.getComponent(entityId, MockComponent.class).orElseThrow());
    assertNotEquals(first, second);
  }

  @Test
  void spawnEntity_returnsDistinctIds() {
    World world = new World();
    long a = world.spawnEntity();
    long b = world.spawnEntity();
    long c = world.spawnEntity();

    assertNotEquals(a, b);
    assertNotEquals(b, c);
    assertNotEquals(a, c);
  }

  @Test
  void hasComponent_falseWhenTypeMissing() {
    World world = new World();
    long entityId = world.spawnEntity();

    assertFalse(world.hasComponent(entityId, MockComponent.class));
    assertTrue(world.getComponent(entityId, MockComponent.class).isEmpty());
  }

  private static final class MockComponent implements Component {}
}
