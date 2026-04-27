package oogasalad.model.authoring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class GameParameterTest {

  @Test
  void accessors_andGetDefaultAlias() {
    GameParameter p = new GameParameter("number", 7);
    assertEquals("number", p.type());
    assertEquals(7, p.defaultValue());
    assertEquals(7, p.getDefault());
  }

  @Test
  void stringAndBooleanDefaults() {
    assertEquals("x", new GameParameter("string", "x").getDefault());
    assertEquals(Boolean.TRUE, new GameParameter("boolean", true).getDefault());
  }

  @Test
  void nullDefault_allowedByRecord() {
    GameParameter p = new GameParameter("string", null);
    assertNull(p.defaultValue());
    assertNull(p.getDefault());
  }
}
