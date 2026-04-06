package oogasalad.model.ecs;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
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
    assertTrue(world.getEntitiesWithComponent(MockComponent.class).isEmpty());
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
  void addComponent_sameType_replacesPreviousInstanceInEntityAndComponentMajorIndices() {
    World world = new World();
    long entityId = world.spawnEntity();
    MockComponent first = new MockComponent();
    MockComponent second = new MockComponent();
    world.addComponent(entityId, first);
    world.addComponent(entityId, second);

    assertSame(second, world.getComponent(entityId, MockComponent.class).orElseThrow());
    assertNotEquals(first, second);

    Map<Long, MockComponent> byType = world.getEntitiesWithComponent(MockComponent.class);
    assertEquals(1, byType.size());
    assertSame(second, byType.get(entityId));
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

  @Test
  void getEntitiesWithComponent_entityWithComponent_isolatedFromEntitiesWithoutThatComponent() {
    World world = new World();
    long entityA = world.spawnEntity();
    long entityB = world.spawnEntity();
    world.addComponent(entityA, new MockComponent());

    Map<Long, MockComponent> entitiesHavingMock =
        world.getEntitiesWithComponent(MockComponent.class);

    assertEquals(1, entitiesHavingMock.size());
    assertTrue(entitiesHavingMock.containsKey(entityA));
    assertFalse(entitiesHavingMock.containsKey(entityB));
  }

  @Test
  void getEntitiesWithComponent_threeEntitiesTwoGivenComponent_returnsMapOfSizeTwo() {
    World world = new World();
    long firstEntity = world.spawnEntity();
    long secondEntity = world.spawnEntity();
    long thirdEntity = world.spawnEntity();
    world.addComponent(firstEntity, new MockComponent());
    world.addComponent(secondEntity, new MockComponent());

    Map<Long, MockComponent> entitiesHavingMock =
        world.getEntitiesWithComponent(MockComponent.class);
    assertEquals(2, entitiesHavingMock.size());
    assertTrue(entitiesHavingMock.containsKey(firstEntity));
    assertTrue(entitiesHavingMock.containsKey(secondEntity));
    assertFalse(entitiesHavingMock.containsKey(thirdEntity));
  }

  @Test
  void destroyEntity_preservesOtherEntitiesInComponentTypeQuery() {
    World world = new World();
    long entityA = world.spawnEntity();
    long entityB = world.spawnEntity();
    MockComponent componentOnEntityB = new MockComponent();
    world.addComponent(entityA, new MockComponent());
    world.addComponent(entityB, componentOnEntityB);

    world.destroyEntity(entityA);

    Map<Long, MockComponent> entitiesHavingMock =
        world.getEntitiesWithComponent(MockComponent.class);
    assertEquals(1, entitiesHavingMock.size());
    assertTrue(entitiesHavingMock.containsKey(entityB));
    assertSame(componentOnEntityB, entitiesHavingMock.get(entityB));
    assertSame(componentOnEntityB, world.getComponent(entityB, MockComponent.class).orElseThrow());
  }

  @Test
  void getEntitiesWithComponent_returnsUnmodifiableLiveView() {
    World world = new World();
    long entityId = world.spawnEntity();
    world.addComponent(entityId, new MockComponent());
    Map<Long, MockComponent> entitiesHavingMock =
        world.getEntitiesWithComponent(MockComponent.class);

    assertThrows(UnsupportedOperationException.class, entitiesHavingMock::clear);
    assertThrows(
        UnsupportedOperationException.class,
        () -> entitiesHavingMock.put(entityId, new MockComponent()));
  }

  @Test
  void getEntitiesWithComponent_rejectsNullComponentType() {
    World world = new World();

    assertThrows(NullPointerException.class, () -> world.getEntitiesWithComponent(null));
  }

  @Test
  void getEntitiesWithComponent_typeNeverRegistered_returnsEmptyMapThatRejectsStructuralChange() {
    World world = new World();
    world.spawnEntity();

    Map<Long, UnusedComponent> row = world.getEntitiesWithComponent(UnusedComponent.class);
    assertTrue(row.isEmpty());
    assertThrows(
        UnsupportedOperationException.class, () -> row.put(1L, new UnusedComponent()));
  }

  @Test
  void getEntitiesWithComponent_interfaceKeyReturnsEmptyWhenOnlyConcreteImplementationsStored() {
    World world = new World();
    long entityId = world.spawnEntity();
    world.addComponent(entityId, new PlayerSprite());

    assertTrue(world.getEntitiesWithComponent(SpriteFace.class).isEmpty());
    Map<Long, PlayerSprite> concrete = world.getEntitiesWithComponent(PlayerSprite.class);
    assertEquals(1, concrete.size());
    assertTrue(concrete.containsKey(entityId));
  }

  @Test
  void getEntitiesWithComponent_liveViewReflectsSubsequentAddOnSameMapReference() {
    World world = new World();
    long firstEntity = world.spawnEntity();
    long secondEntity = world.spawnEntity();
    world.addComponent(firstEntity, new MockComponent());

    Map<Long, MockComponent> view = world.getEntitiesWithComponent(MockComponent.class);
    assertEquals(1, view.size());

    world.addComponent(secondEntity, new MockComponent());
    assertEquals(2, view.size());
    assertTrue(view.containsKey(secondEntity));
  }

  @Test
  void destroyEntity_entityWithNoComponents_doesNotCorruptComponentMajorIndexForOtherEntities() {
    World world = new World();
    long bareEntity = world.spawnEntity();
    long equippedEntity = world.spawnEntity();
    MockComponent only = new MockComponent();
    world.addComponent(equippedEntity, only);

    world.destroyEntity(bareEntity);

    assertFalse(world.entityExists(bareEntity));
    Map<Long, MockComponent> row = world.getEntitiesWithComponent(MockComponent.class);
    assertEquals(1, row.size());
    assertSame(only, row.get(equippedEntity));
  }

  private static final class MockComponent implements Component {}

  private static final class UnusedComponent implements Component {}

  private interface SpriteFace extends Component {}

  private static final class PlayerSprite implements SpriteFace {}
}
