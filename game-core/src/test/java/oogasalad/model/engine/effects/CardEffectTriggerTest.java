package oogasalad.model.engine.effects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class CardEffectTriggerTest {

  @Test
  void jsonNames_matchLoaderConvention() {
    assertEquals("onPlay", CardEffectTrigger.ON_PLAY.jsonName());
    assertEquals("onDraw", CardEffectTrigger.ON_DRAW.jsonName());
    assertEquals("onDiscard", CardEffectTrigger.ON_DISCARD.jsonName());
  }

  @Test
  void fromJsonName_null_returnsEmpty() {
    assertTrue(CardEffectTrigger.fromJsonName(null).isEmpty());
  }

  @Test
  void fromJsonName_caseInsensitive() {
    assertEquals(Optional.of(CardEffectTrigger.ON_PLAY), CardEffectTrigger.fromJsonName("ONPLAY"));
    assertEquals(Optional.of(CardEffectTrigger.ON_PLAY), CardEffectTrigger.fromJsonName(" onPlay "));
    assertEquals(Optional.of(CardEffectTrigger.ON_DRAW), CardEffectTrigger.fromJsonName("OnDraw"));
  }

  @Test
  void fromJsonName_unknown_returnsEmpty() {
    assertTrue(CardEffectTrigger.fromJsonName("onTurnStart").isEmpty());
    assertTrue(CardEffectTrigger.fromJsonName("").isEmpty());
  }
}
