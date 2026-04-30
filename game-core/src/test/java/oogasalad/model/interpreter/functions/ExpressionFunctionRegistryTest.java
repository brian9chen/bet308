package oogasalad.model.interpreter.functions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Tests the registry backing expression function dispatch.
 *
 * @author Allen Yao
 */
class ExpressionFunctionRegistryTest {

  private static ExpressionFunction stubFunction(String id, List<String> aliases) {
    return new ExpressionFunction() {
      @Override
      public String id() {
        return id;
      }

      @Override
      public List<String> aliases() {
        return aliases;
      }

      @Override
      public Object apply(ExpressionFunctionContext ctx, List<Object> args) {
        return null;
      }
    };
  }

  @Test
  void register_StubFunction_ResolvesByIdAndAlias() {
    ExpressionFunctionRegistry registry = new ExpressionFunctionRegistry();
    ExpressionFunction function = stubFunction("primary", List.of("alias"));

    registry.register(function);

    assertSame(function, registry.find("primary").orElseThrow());
    assertSame(function, registry.find("alias").orElseThrow());
    assertSame(function, registry.require("primary"));
    assertTrue(registry.contains("alias"));
    assertEquals(2, registry.size());
  }

  @Test
  void find_UnknownOrNull_EmptyOrFalseContains() {
    ExpressionFunctionRegistry registry = new ExpressionFunctionRegistry();

    assertTrue(registry.find("missing").isEmpty());
    assertFalse(registry.contains("missing"));
    assertFalse(registry.contains(null));
  }

  @Test
  void require_UnknownName_ThrowsHistoricalEvaluatorMessage() {
    ExpressionFunctionRegistry registry = new ExpressionFunctionRegistry();

    RuntimeException ex = assertThrows(RuntimeException.class, () -> registry.require("missing"));

    assertEquals("Unknown function: missing", ex.getMessage());
  }

  @Test
  void register_DuplicateAlias_ThrowsIllegalState() {
    ExpressionFunctionRegistry registry = new ExpressionFunctionRegistry();
    registry.register(stubFunction("first", List.of("shared")));

    IllegalStateException ex = assertThrows(
        IllegalStateException.class,
        () -> registry.register(stubFunction("second", List.of("shared"))));

    assertTrue(ex.getMessage().contains("shared"));
  }

  @Test
  void withBuiltins_StandardNames_AreRegisteredInCatalogOrder() {
    ExpressionFunctionRegistry registry = ExpressionFunctionRegistry.withBuiltins();

    for (String id : BuiltinExpressionFunctions.standardFunctionNames()) {
      assertTrue(registry.contains(id), "expected built-in '" + id + "' to be registered");
    }
    assertEquals(BuiltinExpressionFunctions.standardFunctionNames().size(), registry.size());
  }

  @Test
  void withBuiltins_registersAceToFiveLowHand() {
    ExpressionFunctionRegistry registry = ExpressionFunctionRegistry.withBuiltins();

    assertTrue(
        registry.contains("aceToFiveLowHand"),
        "ace-to-five lowball variants need a dedicated low-hand expression");
  }

  @Test
  void register_nullFunction_throwsNullPointer() {
    assertThrows(NullPointerException.class, () -> new ExpressionFunctionRegistry().register(null));
  }

  @Test
  void register_blankPrimaryName_throwsIllegalArgument() {
    ExpressionFunctionRegistry registry = new ExpressionFunctionRegistry();
    ExpressionFunction blankId = stubFunction("  ", List.of());
    assertThrows(IllegalArgumentException.class, () -> registry.register(blankId));
  }

  @Test
  void register_duplicatePrimaryId_throwsIllegalState() {
    ExpressionFunctionRegistry registry = new ExpressionFunctionRegistry();
    registry.register(stubFunction("fn", List.of()));
    IllegalStateException ex =
        assertThrows(
            IllegalStateException.class, () -> registry.register(stubFunction("fn", List.of())));
    assertTrue(ex.getMessage().contains("fn"));
  }

  @Test
  void all_returnsUnmodifiableView() {
    ExpressionFunctionRegistry registry = new ExpressionFunctionRegistry();
    registry.register(stubFunction("only", List.of()));
    assertThrows(UnsupportedOperationException.class, () -> registry.all().clear());
  }
}
