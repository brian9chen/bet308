package oogasalad.model.authoring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import oogasalad.model.authoring.macro.MacroParameterSpec;
import oogasalad.model.authoring.macro.MacroParameterType;
import org.junit.jupiter.api.Test;

class MacroParameterSpecTest {

  @Test
  void constructor_NullKey_ThrowsNullPointerException() {
    assertThrows(NullPointerException.class,
        () -> new MacroParameterSpec(null, MacroParameterType.STRING, "label", null, List.of()));
  }

  @Test
  void constructor_NullType_ThrowsNullPointerException() {
    assertThrows(NullPointerException.class,
        () -> new MacroParameterSpec("k", null, "label", null, List.of()));
  }

  @Test
  void constructor_NullLabel_ThrowsNullPointerException() {
    assertThrows(NullPointerException.class,
        () -> new MacroParameterSpec("k", MacroParameterType.STRING, null, null, List.of()));
  }

  @Test
  void constructor_BlankKey_ThrowsIllegalArgumentException() {
    assertThrows(IllegalArgumentException.class,
        () -> new MacroParameterSpec("   ", MacroParameterType.STRING, "label", null, List.of()));
  }

  @Test
  void constructor_NullOptions_DefaultsToEmptyList() {
    MacroParameterSpec spec =
        new MacroParameterSpec("k", MacroParameterType.STRING, "L", null, null);
    assertTrue(spec.options().isEmpty());
  }

  @Test
  void constructor_OptionsSupplied_StoredAsImmutableCopy() {
    java.util.ArrayList<String> opts = new java.util.ArrayList<>(List.of("x", "y"));
    MacroParameterSpec spec =
        new MacroParameterSpec("k", MacroParameterType.CHOICE, "L", "x", opts);
    opts.add("z");
    assertEquals(List.of("x", "y"), spec.options());
    assertThrows(UnsupportedOperationException.class, () -> spec.options().add("nope"));
  }

  @Test
  void constructor_AnyValidArgs_ExposesAllRecordFields() {
    MacroParameterSpec spec =
        new MacroParameterSpec("zone", MacroParameterType.ZONE_ID, "Zone", "hand", List.of());
    assertEquals("zone", spec.key());
    assertEquals(MacroParameterType.ZONE_ID, spec.type());
    assertEquals("Zone", spec.label());
    assertEquals("hand", spec.defaultValue());
  }
}
