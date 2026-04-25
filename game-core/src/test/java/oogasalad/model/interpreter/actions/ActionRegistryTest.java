package oogasalad.model.interpreter.actions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Tests the registry that backs authored action dispatch.
 *
 * @author Allen Yao
 */
class ActionRegistryTest {

  private static ActionHandler stubHandler(String id) {
    return new ActionHandler() {
      @Override
      public String id() {
        return id;
      }

      @Override
      public void execute(ActionContext ctx, Map<String, Object> params) {}
    };
  }

  @Test
  void register_StubHandler_SameInstanceFromFindOrRequire() {
    ActionRegistry registry = new ActionRegistry();
    ActionHandler h = stubHandler("alpha");
    registry.register(h);

    assertSame(h, registry.find("alpha").orElseThrow());
    assertSame(h, registry.require("alpha"));
    assertTrue(registry.contains("alpha"));
    assertEquals(1, registry.size());
  }

  @Test
  void find_UnknownIdOrNull_EmptyOrFalseContains() {
    ActionRegistry registry = new ActionRegistry();
    assertTrue(registry.find("missing").isEmpty());
    assertFalse(registry.contains("missing"));
    assertFalse(registry.contains(null));
  }

  @Test
  void require_UnknownId_ThrowsHistoricalExecutorMessage() {
    ActionRegistry registry = new ActionRegistry();
    RuntimeException ex = assertThrows(RuntimeException.class, () -> registry.require("missing"));
    assertEquals("Unknown action: missing", ex.getMessage());
  }

  @Test
  void register_DuplicateId_ThrowsIllegalState() {
    ActionRegistry registry = new ActionRegistry();
    registry.register(stubHandler("dup"));

    IllegalStateException ex = assertThrows(
        IllegalStateException.class, () -> registry.register(stubHandler("dup")));
    assertTrue(ex.getMessage().contains("dup"));
  }

  @Test
  void withBuiltins_StandardSet_IncludesAllExecutorActions() {
    ActionRegistry registry = ActionRegistry.withBuiltins();

    List<String> ids = registry.all().stream().map(ActionHandler::id).toList();
    for (String id : BuiltinActionHandlers.standardActionIds()) {
      assertTrue(registry.contains(id), "expected built-in '" + id + "' to be registered");
    }
    assertEquals(BuiltinActionHandlers.standardActionIds(), ids);
    assertEquals(BuiltinActionHandlers.standardActionIds().size(), registry.size());
  }
}
