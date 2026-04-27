package oogasalad.model.authoring;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class PoolDefinitionTest {

  @Test
  void record_fields() {
    PoolDefinition p = new PoolDefinition("pot", 0);
    assertEquals("pot", p.id());
    assertEquals(0, p.initialValue());
  }

  @Test
  void nonZeroInitial() {
    assertEquals(500, new PoolDefinition("side", 500).initialValue());
  }
}
