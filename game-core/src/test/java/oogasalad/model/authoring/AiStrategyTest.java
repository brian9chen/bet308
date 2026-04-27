package oogasalad.model.authoring;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AiStrategyTest {

  @Test
  void stringParam_PresentString_ReturnsValue() {
    AiStrategy s = new AiStrategy("priorityMatch", Map.of("zone", "hand"));
    assertEquals("hand", s.stringParam("zone", "default"));
  }

  @Test
  void stringParam_MissingKey_ReturnsDefault() {
    AiStrategy s = new AiStrategy("type", Map.of("foo", "bar"));
    assertEquals("fallback", s.stringParam("missing", "fallback"));
  }

  @Test
  void stringParam_NonStringValue_ReturnsDefault() {
    AiStrategy s = new AiStrategy("type", Map.of("zone", 42));
    assertEquals("default", s.stringParam("zone", "default"));
  }

  @Test
  void stringParam_NullParamsMap_ReturnsDefault() {
    AiStrategy s = new AiStrategy("type", null);
    assertEquals("default", s.stringParam("any", "default"));
  }

  @Test
  void intParam_NumberValue_ReturnsIntValue() {
    AiStrategy s = new AiStrategy("type", Map.of("threshold", 17));
    assertEquals(17, s.intParam("threshold", 0));
  }

  @Test
  void intParam_FloatValue_TruncatesToInt() {
    AiStrategy s = new AiStrategy("type", Map.of("threshold", 17.9));
    assertEquals(17, s.intParam("threshold", 0));
  }

  @Test
  void intParam_NonNumber_ReturnsDefault() {
    AiStrategy s = new AiStrategy("type", Map.of("threshold", "high"));
    assertEquals(99, s.intParam("threshold", 99));
  }

  @Test
  void intParam_NullParams_ReturnsDefault() {
    AiStrategy s = new AiStrategy("type", null);
    assertEquals(7, s.intParam("any", 7));
  }

  @Test
  void doubleParam_NumberValue_ReturnsDoubleValue() {
    AiStrategy s = new AiStrategy("type", Map.of("rate", 0.75));
    assertEquals(0.75, s.doubleParam("rate", 0.0));
  }

  @Test
  void doubleParam_IntegerValue_ReturnsCastedDouble() {
    AiStrategy s = new AiStrategy("type", Map.of("rate", 3));
    assertEquals(3.0, s.doubleParam("rate", 0.0));
  }

  @Test
  void doubleParam_NonNumber_ReturnsDefault() {
    AiStrategy s = new AiStrategy("type", Map.of("rate", "fast"));
    assertEquals(1.5, s.doubleParam("rate", 1.5));
  }

  @Test
  void doubleParam_NullParams_ReturnsDefault() {
    AiStrategy s = new AiStrategy("type", null);
    assertEquals(2.5, s.doubleParam("rate", 2.5));
  }

  @Test
  void params_NullValueInsideMap_StringParamReturnsDefault() {
    Map<String, Object> map = new HashMap<>();
    map.put("zone", null);
    AiStrategy s = new AiStrategy("type", map);
    assertEquals("default", s.stringParam("zone", "default"));
  }
}
