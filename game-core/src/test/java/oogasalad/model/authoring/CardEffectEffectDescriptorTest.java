package oogasalad.model.authoring;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import oogasalad.model.authoring.CardEffect.EffectDescriptor;
import org.junit.jupiter.api.Test;

class CardEffectEffectDescriptorTest {

  @Test
  void intParam_readsNumber() {
    EffectDescriptor d = new EffectDescriptor("penaltyDraw", Map.of("amount", 3));
    assertEquals(3, d.intParam("amount", 0));
  }

  @Test
  void intParam_missingUsesDefault() {
    EffectDescriptor d = new EffectDescriptor("x", Map.of());
    assertEquals(7, d.intParam("amount", 7));
  }

  @Test
  void intParam_nonNumericUsesDefault() {
    EffectDescriptor d = new EffectDescriptor("x", Map.of("amount", "nope"));
    assertEquals(2, d.intParam("amount", 2));
  }

  @Test
  void intParam_nullParamsMap_usesDefault() {
    EffectDescriptor d = new EffectDescriptor("x", null);
    assertEquals(1, d.intParam("k", 1));
  }
}
